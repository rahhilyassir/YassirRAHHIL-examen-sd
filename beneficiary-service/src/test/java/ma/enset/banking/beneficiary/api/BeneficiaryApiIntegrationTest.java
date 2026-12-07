package ma.enset.banking.beneficiary.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ma.enset.banking.beneficiary.domain.BeneficiaryStatus;
import ma.enset.banking.beneficiary.projection.BeneficiaryProjectionRebuildService;
import ma.enset.banking.beneficiary.projection.BeneficiaryView;
import ma.enset.banking.beneficiary.projection.BeneficiaryViewRepository;
import ma.enset.banking.beneficiary.testsupport.TestEventStoreConfig;
import ma.enset.banking.beneficiary.testsupport.TestRibs;
import ma.enset.banking.common.security.JwtTokenService;
import org.axonframework.eventsourcing.eventstore.EventStore;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestEventStoreConfig.class)
class BeneficiaryApiIntegrationTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private JwtTokenService jwtTokenService;
    @Autowired
    private BeneficiaryViewRepository viewRepository;
    @Autowired
    private BeneficiaryProjectionRebuildService rebuildService;
    @Autowired
    private EventStore eventStore;

    @Test
    void createsReadsAndListsBeneficiaryForItsOwner() throws Exception {
        String rib = TestRibs.unique(201);
        JsonNode created = create("CUST-001", rib, "Mouna", "Alaoui", customerToken("CUST-001"));

        String id = created.path("beneficiary").path("id").asText();
        assertThat(id).isNotBlank();
        assertThat(created.path("beneficiary").path("status").asText()).isEqualTo("ACTIVE");

        mvc.perform(get("/api/beneficiaries/{id}", id).header(HttpHeaders.AUTHORIZATION, customerToken("CUST-001")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rib").value(rib))
                .andExpect(jsonPath("$.firstName").value("Mouna"));

        MvcResult list = mvc.perform(get("/api/beneficiaries")
                        .param("query", "Alaoui")
                        .header(HttpHeaders.AUTHORIZATION, customerToken("CUST-001")))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode rows = objectMapper.readTree(list.getResponse().getContentAsString());
        assertThat(rows.findValuesAsText("id")).contains(id);
    }

    @Test
    void rejectsBadRibChecksum() throws Exception {
        String badRib = TestRibs.withBadChecksum("0117800000123456789012");

        mvc.perform(post("/api/beneficiaries")
                        .header(HttpHeaders.AUTHORIZATION, customerToken("CUST-001"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of(
                                "firstName", "Test",
                                "lastName", "User",
                                "rib", badRib,
                                "personType", "INDIVIDUAL"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("RIB_CHECKSUM"));
    }

    @Test
    void rejectsMissingRequiredFields() throws Exception {
        mvc.perform(post("/api/beneficiaries")
                        .header(HttpHeaders.AUTHORIZATION, customerToken("CUST-001"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("lastName", "User"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void rejectsDuplicateRibForSameCustomer() throws Exception {
        String rib = TestRibs.unique(202);
        create("CUST-001", rib, "Yassir", "Rahhil", customerToken("CUST-001"));

        mvc.perform(post("/api/beneficiaries")
                        .header(HttpHeaders.AUTHORIZATION, customerToken("CUST-001"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of(
                                "firstName", "Other",
                                "lastName", "Name",
                                "rib", rib,
                                "personType", "INDIVIDUAL"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("BENEFICIARY_ALREADY_EXISTS"));
    }

    @Test
    void sameRibCanBelongToAnotherCustomer() throws Exception {
        String rib = TestRibs.unique(203);
        create("CUST-001", rib, "Owner", "One", customerToken("CUST-001"));

        mvc.perform(post("/api/beneficiaries")
                        .header(HttpHeaders.AUTHORIZATION, customerToken("CUST-002"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of(
                                "firstName", "Owner",
                                "lastName", "Two",
                                "rib", rib,
                                "personType", "INDIVIDUAL"))))
                .andExpect(status().isCreated());
    }

    @Test
    void isolatesBeneficiariesBetweenCustomers() throws Exception {
        String rib = TestRibs.unique(204);
        JsonNode created = create("CUST-001", rib, "Private", "Record", customerToken("CUST-001"));
        String id = created.path("beneficiary").path("id").asText();

        mvc.perform(get("/api/beneficiaries/{id}", id).header(HttpHeaders.AUTHORIZATION, customerToken("CUST-002")))
                .andExpect(status().isNotFound());

        mvc.perform(post("/api/beneficiaries/{id}/deactivate", id)
                        .header(HttpHeaders.AUTHORIZATION, customerToken("CUST-002")))
                .andExpect(status().isNotFound());
    }

    @Test
    void requiresAuthentication() throws Exception {
        mvc.perform(get("/api/beneficiaries"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void deactivationIsIdempotentAndProjected() throws Exception {
        String id = create("CUST-001", TestRibs.unique(205), "Yassir", "Rahhil", customerToken("CUST-001"))
                .path("beneficiary").path("id").asText();

        mvc.perform(post("/api/beneficiaries/{id}/deactivate", id)
                        .header(HttpHeaders.AUTHORIZATION, customerToken("CUST-001")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INACTIVE"));

        mvc.perform(post("/api/beneficiaries/{id}/deactivate", id)
                        .header(HttpHeaders.AUTHORIZATION, customerToken("CUST-001")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("INACTIVE"));
    }

    @Test
    void eventsAreStoredAndProjectionCanBeRebuilt() throws Exception {
        String rib = TestRibs.unique(206);
        String id = create("CUST-001", rib, "Rebuild", "Me", customerToken("CUST-001"))
                .path("beneficiary").path("id").asText();

        long eventCount = eventStore.readEvents(id).asStream().count();
        assertThat(eventCount).isEqualTo(1);

        mvc.perform(post("/api/beneficiaries/{id}/deactivate", id)
                        .header(HttpHeaders.AUTHORIZATION, customerToken("CUST-001")))
                .andExpect(status().isOk());

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            BeneficiaryView view = viewRepository.findById(id).orElseThrow();
            assertThat(view.getStatus()).isEqualTo(BeneficiaryStatus.INACTIVE);
        });

        BeneficiaryProjectionRebuildService.ProjectionRebuildResult first = rebuildService.rebuild();
        assertThat(first.eventsReplayed()).isGreaterThanOrEqualTo(2);
        assertThat(viewRepository.findById(id).orElseThrow().getStatus()).isEqualTo(BeneficiaryStatus.INACTIVE);

        BeneficiaryProjectionRebuildService.ProjectionRebuildResult second = rebuildService.rebuild();
        assertThat(second.eventsReplayed()).isEqualTo(first.eventsReplayed());
        assertThat(viewRepository.count()).isGreaterThanOrEqualTo(1);
    }

    @Test
    void onlyOperatorCanTriggerProjectionRebuild() throws Exception {
        mvc.perform(post("/internal/projections/beneficiaries/rebuild")
                        .header(HttpHeaders.AUTHORIZATION, customerToken("CUST-001")))
                .andExpect(status().isForbidden());

        mvc.perform(post("/internal/projections/beneficiaries/rebuild")
                        .header(HttpHeaders.AUTHORIZATION, token("OPS-001", "Operator", "OPERATOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rebuiltAt").exists());
    }

    private JsonNode create(String customerId, String rib, String firstName, String lastName, String token)
            throws Exception {
        MvcResult result = mvc.perform(post("/api/beneficiaries")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of(
                                "firstName", firstName,
                                "lastName", lastName,
                                "rib", rib,
                                "personType", "INDIVIDUAL"))))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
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
