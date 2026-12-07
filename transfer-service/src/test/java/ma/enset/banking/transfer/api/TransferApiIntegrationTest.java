package ma.enset.banking.transfer.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ma.enset.banking.common.error.BusinessRuleException;
import ma.enset.banking.common.security.JwtTokenService;
import ma.enset.banking.transfer.account.AccountBalancePort;
import ma.enset.banking.transfer.beneficiary.BeneficiaryEligibilityPort;
import ma.enset.banking.transfer.beneficiary.BeneficiarySnapshot;
import ma.enset.banking.transfer.domain.TransferStatus;
import ma.enset.banking.transfer.projection.TransferProjectionRebuildService;
import ma.enset.banking.transfer.projection.TransferView;
import ma.enset.banking.transfer.projection.TransferViewRepository;
import ma.enset.banking.transfer.testsupport.TestEventStoreConfig;
import ma.enset.banking.transfer.testsupport.TestRibs;
import org.axonframework.eventsourcing.eventstore.EventStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestEventStoreConfig.class)
class TransferApiIntegrationTest {

    private static final String BENEFICIARY = "f1e2d3c4-0000-4000-8000-000000000001";
    private static final String SOURCE_RIB = TestRibs.unique(400);

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private JwtTokenService jwtTokenService;
    @Autowired
    private TransferViewRepository viewRepository;
    @Autowired
    private TransferProjectionRebuildService rebuildService;
    @Autowired
    private EventStore eventStore;

    @MockitoBean
    private BeneficiaryEligibilityPort beneficiaryEligibilityPort;
    @MockitoBean
    private AccountBalancePort accountBalancePort;

    @BeforeEach
    void setUpPorts() {
        lenient().when(beneficiaryEligibilityPort.requireEligible(anyString(), anyString()))
                .thenAnswer(invocation -> {
                    String id = invocation.getArgument(0);
                    if (BENEFICIARY.equals(id)) {
                        return new BeneficiarySnapshot(BENEFICIARY, "CUST-001", "Mouna", "Alaoui",
                                "022780000098765432101218", "INDIVIDUAL", "ACTIVE");
                    }
                    throw BusinessRuleException.notFound("BENEFICIARY_NOT_FOUND",
                            "Beneficiary not found or not accessible.");
                });
        lenient().when(accountBalancePort.check(anyString(), any(BigDecimal.class)))
                .thenAnswer(invocation -> {
                    BigDecimal amount = invocation.getArgument(1);
                    return new AccountBalancePort.BalanceCheck(
                            amount.compareTo(new BigDecimal("5000.00")) <= 0,
                            new BigDecimal("5000.00"), "MAD");
                });
        lenient().when(accountBalancePort.simulatedAvailableBalance(anyString()))
                .thenReturn(new BigDecimal("5132.00"));
    }

    @Test
    void createsPendingTransferAndReadsItBack() throws Exception {
        JsonNode created = createTransfer("idem-" + UUID.randomUUID(), new BigDecimal("150.00"), "CUST-001");
        String id = created.path("transfer").path("id").asText();
        assertThat(id).isNotBlank();

        awaitProjection(id, "CUST-001");
        mvc.perform(get("/api/transfers/{id}", id).header(HttpHeaders.AUTHORIZATION, customerToken("CUST-001")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.amount").value(150.00))
                .andExpect(jsonPath("$.type").value("NORMAL"));

        mvc.perform(get("/api/transfers").header(HttpHeaders.AUTHORIZATION, customerToken("CUST-001")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '" + id + "')]").exists());

        assertThat(eventStore.readEvents(id).asStream().count()).isEqualTo(1);
    }

    @Test
    void rejectsExactlyOneHundredAndBelowWithoutCallingExternalPorts() throws Exception {
        mvc.perform(post("/api/transfers")
                        .header(HttpHeaders.AUTHORIZATION, customerToken("CUST-001"))
                        .header("Idempotency-Key", "amount-100")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(transferJson(new BigDecimal("100.00"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("TRANSFER_AMOUNT_TOO_LOW"));

        mvc.perform(post("/api/transfers")
                        .header(HttpHeaders.AUTHORIZATION, customerToken("CUST-001"))
                        .header("Idempotency-Key", "amount-99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(transferJson(new BigDecimal("99.99"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("TRANSFER_AMOUNT_TOO_LOW"));

        verifyNoInteractions(beneficiaryEligibilityPort);
    }

    @Test
    void operatorCanReadTheModerationQueueAndDetails() throws Exception {
        String id = createId("idem-" + UUID.randomUUID(), new BigDecimal("175.00"));
        awaitProjection(id, "CUST-001");
        String operator = token("OPS-001", "Operator", "OPERATOR");

        mvc.perform(get("/api/transfers").param("status", "PENDING")
                        .header(HttpHeaders.AUTHORIZATION, operator))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '" + id + "')]").exists());

        mvc.perform(get("/api/transfers/{id}", id)
                        .header(HttpHeaders.AUTHORIZATION, operator))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerId").value("CUST-001"));
    }

    @Test
    void rejectsInsufficientSimulatedBalance() throws Exception {
        when(accountBalancePort.check(anyString(), any(BigDecimal.class)))
                .thenReturn(new AccountBalancePort.BalanceCheck(false, new BigDecimal("50.00"), "MAD"));
        long before = viewRepository.count();

        mvc.perform(post("/api/transfers")
                        .header(HttpHeaders.AUTHORIZATION, customerToken("CUST-001"))
                        .header("Idempotency-Key", "insufficient")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(transferJson(new BigDecimal("150.00"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("TRANSFER_INSUFFICIENT_BALANCE"));

        assertThat(viewRepository.count()).isEqualTo(before);
    }

    @Test
    void rejectsInactiveOrForeignBeneficiary() throws Exception {
        when(beneficiaryEligibilityPort.requireEligible(eq(BENEFICIARY), anyString()))
                .thenThrow(BusinessRuleException.unprocessable("BENEFICIARY_INACTIVE",
                        "The beneficiary is inactive."));

        mvc.perform(post("/api/transfers")
                        .header(HttpHeaders.AUTHORIZATION, customerToken("CUST-001"))
                        .header("Idempotency-Key", "inactive-ben")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(transferJson(new BigDecimal("150.00"))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("BENEFICIARY_INACTIVE"));
    }

    @Test
    void rejectsInvalidSourceRibChecksum() throws Exception {
        mvc.perform(post("/api/transfers")
                        .header(HttpHeaders.AUTHORIZATION, customerToken("CUST-001"))
                        .header("Idempotency-Key", "bad-rib")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of(
                                "beneficiaryId", BENEFICIARY,
                                "sourceAccountRib", TestRibs.withBadChecksum("0117800000123456789012"),
                                "amount", new BigDecimal("150.00"),
                                "description", "Rent",
                                "type", "NORMAL"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SOURCE_RIB_CHECKSUM"));
    }

    @Test
    void executesPendingTransferIdempotently() throws Exception {
        String id = createId("idem-" + UUID.randomUUID(), new BigDecimal("200.00"));
        awaitProjection(id, "CUST-001");

        mvc.perform(post("/api/transfers/{id}/execute", id)
                        .header(HttpHeaders.AUTHORIZATION, customerToken("CUST-001")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EXECUTED"));

        mvc.perform(post("/api/transfers/{id}/execute", id)
                        .header(HttpHeaders.AUTHORIZATION, customerToken("CUST-001")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EXECUTED"));

        assertThat(eventStore.readEvents(id).asStream().count()).isEqualTo(2);

        mvc.perform(post("/api/transfers/{id}/cancel", id)
                        .header(HttpHeaders.AUTHORIZATION, customerToken("CUST-001")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TRANSFER_TERMINAL_STATE"));
    }

    @Test
    void cancelsPendingTransferIdempotently() throws Exception {
        String id = createId("idem-" + UUID.randomUUID(), new BigDecimal("250.00"));
        awaitProjection(id, "CUST-001");

        mvc.perform(post("/api/transfers/{id}/cancel", id)
                        .header(HttpHeaders.AUTHORIZATION, customerToken("CUST-001"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("reason", "Changed my mind"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELED"))
                .andExpect(jsonPath("$.reason").value("Changed my mind"));

        mvc.perform(post("/api/transfers/{id}/cancel", id)
                        .header(HttpHeaders.AUTHORIZATION, customerToken("CUST-001")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELED"));

        mvc.perform(post("/api/transfers/{id}/execute", id)
                        .header(HttpHeaders.AUTHORIZATION, customerToken("CUST-001")))
                .andExpect(status().isConflict());
    }

    @Test
    void operatorCanRejectAnyTransferButCustomerCannot() throws Exception {
        String id = createId("idem-" + UUID.randomUUID(), new BigDecimal("300.00"));
        awaitProjection(id, "CUST-001");

        mvc.perform(post("/api/transfers/{id}/reject", id)
                        .header(HttpHeaders.AUTHORIZATION, customerToken("CUST-001"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("reason", "Suspicious"))))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/transfers/{id}/reject", id)
                        .header(HttpHeaders.AUTHORIZATION, token("OPS-001", "Operator", "OPERATOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("reason", "Suspicious"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.reason").value("Suspicious"));

        mvc.perform(post("/api/transfers/{id}/execute", id)
                        .header(HttpHeaders.AUTHORIZATION, customerToken("CUST-001")))
                .andExpect(status().isConflict());
    }

    @Test
    void isolatesTransfersBetweenCustomers() throws Exception {
        String id = createId("idem-" + UUID.randomUUID(), new BigDecimal("150.00"));
        awaitProjection(id, "CUST-001");

        mvc.perform(get("/api/transfers/{id}", id).header(HttpHeaders.AUTHORIZATION, customerToken("CUST-002")))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/transfers/{id}/cancel", id)
                        .header(HttpHeaders.AUTHORIZATION, customerToken("CUST-002")))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/transfers/{id}/execute", id)
                        .header(HttpHeaders.AUTHORIZATION, customerToken("CUST-002")))
                .andExpect(status().isNotFound());
    }

    @Test
    void idempotentRetryReturnsSameTransferAndKeyReuseConflicts() throws Exception {
        String key = "idem-" + UUID.randomUUID();
        JsonNode first = createTransfer(key, new BigDecimal("150.00"), "CUST-001");
        String id = first.path("transfer").path("id").asText();

        mvc.perform(post("/api/transfers")
                        .header(HttpHeaders.AUTHORIZATION, customerToken("CUST-001"))
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(transferJson(new BigDecimal("150.00"))))
                .andExpect(status().is2xxSuccessful())
                .andExpect(header().string("Idempotent-Replay", "true"))
                .andExpect(jsonPath("$.transfer.id").value(id));

        mvc.perform(post("/api/transfers")
                        .header(HttpHeaders.AUTHORIZATION, customerToken("CUST-001"))
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(transferJson(new BigDecimal("151.00"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REUSED"));
    }

    @Test
    void requiresAuthentication() throws Exception {
        mvc.perform(get("/api/transfers"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void exposesClearlySimulatedSourceAccounts() throws Exception {
        mvc.perform(get("/api/transfers/source-accounts")
                        .header(HttpHeaders.AUTHORIZATION, customerToken("CUST-001")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].simulated").value(true))
                .andExpect(jsonPath("$[0].currency").value("MAD"));
    }

    @Test
    void rebuildRestoresProjectionAndRequiresOperator() throws Exception {
        String id = createId("idem-" + UUID.randomUUID(), new BigDecimal("150.00"));
        awaitProjection(id, "CUST-001");
        mvc.perform(post("/api/transfers/{id}/cancel", id)
                        .header(HttpHeaders.AUTHORIZATION, customerToken("CUST-001")))
                .andExpect(status().isOk());

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            TransferView view = viewRepository.findById(id).orElseThrow();
            assertThat(view.getStatus()).isEqualTo(TransferStatus.CANCELED);
        });

        TransferProjectionRebuildService.ProjectionRebuildResult result = rebuildService.rebuild();
        assertThat(result.eventsReplayed()).isGreaterThanOrEqualTo(2);
        assertThat(viewRepository.findById(id).orElseThrow().getStatus()).isEqualTo(TransferStatus.CANCELED);

        mvc.perform(post("/internal/projections/transfers/rebuild")
                        .header(HttpHeaders.AUTHORIZATION, customerToken("CUST-001")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/internal/projections/transfers/rebuild")
                        .header(HttpHeaders.AUTHORIZATION, token("OPS-001", "Operator", "OPERATOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rebuiltAt").exists());
    }

    private JsonNode createTransfer(String key, BigDecimal amount, String customerId) throws Exception {
        MvcResult result = mvc.perform(post("/api/transfers")
                        .header(HttpHeaders.AUTHORIZATION, customerToken(customerId))
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(transferJson(amount)))
                .andReturn();
        assertThat(result.getResponse().getStatus()).isIn(200, 201, 202);
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private String createId(String key, BigDecimal amount) throws Exception {
        return createTransfer(key, amount, "CUST-001").path("transfer").path("id").asText();
    }

    private void awaitProjection(String id, String customerId) {
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
                mvc.perform(get("/api/transfers/{id}", id)
                                .header(HttpHeaders.AUTHORIZATION, customerToken(customerId)))
                        .andExpect(status().isOk()));
    }

    private String transferJson(BigDecimal amount) throws Exception {
        return json(Map.of(
                "beneficiaryId", BENEFICIARY,
                "sourceAccountRib", SOURCE_RIB,
                "amount", amount,
                "description", "Monthly rent",
                "type", "NORMAL"));
    }

    private String customerToken(String customerId) {
        return token(customerId, "Customer " + customerId, "CUSTOMER");
    }

    private String token(String customerId, String displayName, String... roles) {
        return "Bearer " + jwtTokenService.issue(customerId, displayName, List.of(roles)).token();
    }

    private String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }
}
