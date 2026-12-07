package ma.enset.banking.transfer.domain;

import ma.enset.banking.transfer.testsupport.TestRibs;
import ma.enset.banking.common.error.BusinessRuleException;
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

class TransferAggregateTest {

    private static final String ID = "t1e2d3c4-0000-4000-8000-000000000001";
    private static final String CUSTOMER = "CUST-001";
    private static final String BENEFICIARY = "b1e2d3c4-0000-4000-8000-000000000002";
    private static final String RIB = TestRibs.unique(300);
    private static final Instant REQUESTED_AT = Instant.parse("2026-03-10T10:00:00Z");

    private AggregateTestFixture<TransferAggregate> fixture;

    @BeforeEach
    void setUp() {
        fixture = new AggregateTestFixture<>(TransferAggregate.class);
    }

    @Test
    void requestsValidTransfer() {
        RequestTransferCommand command = request("150.00");

        fixture.givenNoPriorActivity()
                .when(command)
                .expectEvents(new TransferRequestedEvent(
                        ID, CUSTOMER, BENEFICIARY, "Mouna", "Alaoui", RIB,
                        new BigDecimal("150.00"), "MAD", "Rent", TransferType.NORMAL, REQUESTED_AT));
    }

    @Test
    void rejectsExactlyOneHundred() {
        fixture.givenNoPriorActivity()
                .when(request("100.00"))
                .expectNoEvents()
                .expectException(BusinessRuleException.class)
                .expectExceptionMessage("Transfer amount must be strictly greater than 100.00 MAD.");
    }

    @Test
    void rejectsBelowOneHundred() {
        fixture.givenNoPriorActivity()
                .when(request("99.99"))
                .expectNoEvents()
                .expectException(BusinessRuleException.class);
    }

    @Test
    void acceptsJustAboveOneHundred() {
        fixture.givenNoPriorActivity()
                .when(request("100.01"))
                .expectEvents(new TransferRequestedEvent(
                        ID, CUSTOMER, BENEFICIARY, "Mouna", "Alaoui", RIB,
                        new BigDecimal("100.01"), "MAD", "Rent", TransferType.NORMAL, REQUESTED_AT));
    }

    @Test
    void rejectsMoreThanTwoDecimalPlaces() {
        fixture.givenNoPriorActivity()
                .when(request("100.001"))
                .expectNoEvents()
                .expectException(BusinessRuleException.class);
    }

    @Test
    void rejectsBlankDescription() {
        fixture.givenNoPriorActivity()
                .when(new RequestTransferCommand(ID, CUSTOMER, BENEFICIARY, "Mouna", "Alaoui", RIB,
                        new BigDecimal("150.00"), "MAD", "   ", TransferType.NORMAL, REQUESTED_AT))
                .expectNoEvents()
                .expectException(BusinessRuleException.class);
    }

    @Test
    void rejectsUnsupportedCurrency() {
        fixture.givenNoPriorActivity()
                .when(new RequestTransferCommand(ID, CUSTOMER, BENEFICIARY, "Mouna", "Alaoui", RIB,
                        new BigDecimal("150.00"), "EUR", "Rent", TransferType.NORMAL, REQUESTED_AT))
                .expectNoEvents()
                .expectException(BusinessRuleException.class);
    }

    @Test
    void executesPendingTransfer() {
        Instant at = Instant.parse("2026-03-11T09:00:00Z");
        fixture.given(requested())
                .when(new ExecuteTransferCommand(ID, CUSTOMER, at))
                .expectEvents(new TransferExecutedEvent(ID, CUSTOMER, CUSTOMER, at));
    }

    @Test
    void cancelsPendingTransfer() {
        Instant at = Instant.parse("2026-03-11T09:00:00Z");
        fixture.given(requested())
                .when(new CancelTransferCommand(ID, CUSTOMER, "Changed my mind", at))
                .expectEvents(new TransferCanceledEvent(ID, CUSTOMER, CUSTOMER, "Changed my mind", at));
    }

    @Test
    void rejectsPendingTransferWithReason() {
        Instant at = Instant.parse("2026-03-11T09:00:00Z");
        fixture.given(requested())
                .when(new RejectTransferCommand(ID, "OPS-001", "Compliance review", at))
                .expectEvents(new TransferRejectedEvent(ID, CUSTOMER, "OPS-001", "Compliance review", at));
    }

    @Test
    void repeatingSameTerminalCommandIsIdempotentAndEmitsNoDuplicateEvent() {
        Instant at = Instant.parse("2026-03-11T09:00:00Z");
        fixture.given(requested(), new TransferExecutedEvent(ID, CUSTOMER, CUSTOMER, at))
                .when(new ExecuteTransferCommand(ID, CUSTOMER, at.plusSeconds(10)))
                .expectNoEvents();
    }

    @Test
    void rejectsCancelAfterExecution() {
        fixture.given(requested(), new TransferExecutedEvent(
                        ID, CUSTOMER, CUSTOMER, Instant.parse("2026-03-11T09:00:00Z")))
                .when(new CancelTransferCommand(ID, CUSTOMER, null, Instant.now()))
                .expectNoEvents()
                .expectException(BusinessRuleException.class)
                .expectExceptionMessage("Cannot cancel a transfer in status EXECUTED.");
    }

    @Test
    void rejectsExecuteAfterCancellation() {
        fixture.given(requested(), new TransferCanceledEvent(
                        ID, CUSTOMER, CUSTOMER, "Canceled", Instant.parse("2026-03-11T09:00:00Z")))
                .when(new ExecuteTransferCommand(ID, CUSTOMER, Instant.now()))
                .expectNoEvents()
                .expectException(BusinessRuleException.class)
                .expectExceptionMessage("Cannot execute a transfer in status CANCELED.");
    }

    @Test
    void rejectsRejectAfterExecution() {
        fixture.given(requested(), new TransferExecutedEvent(
                        ID, CUSTOMER, CUSTOMER, Instant.parse("2026-03-11T09:00:00Z")))
                .when(new RejectTransferCommand(ID, "OPS-001", "Too late", Instant.now()))
                .expectNoEvents()
                .expectException(BusinessRuleException.class)
                .expectExceptionMessage("Cannot reject a transfer in status EXECUTED.");
    }

    @Test
    void rejectsCancelByAnotherCustomer() {
        fixture.given(requested())
                .when(new CancelTransferCommand(ID, "CUST-002", null, Instant.now()))
                .expectNoEvents()
                .expectException(BusinessRuleException.class)
                .expectExceptionMessage("Transfer not found.");
    }

    @Test
    void rejectsExecuteByAnotherCustomer() {
        fixture.given(requested())
                .when(new ExecuteTransferCommand(ID, "CUST-002", Instant.now()))
                .expectNoEvents()
                .expectException(BusinessRuleException.class);
    }

    @Test
    void rejectsRejectWithoutReason() {
        fixture.given(requested())
                .when(new RejectTransferCommand(ID, "OPS-001", " ", Instant.now()))
                .expectNoEvents()
                .expectException(BusinessRuleException.class);
    }

    private RequestTransferCommand request(String amount) {
        return new RequestTransferCommand(
                ID, CUSTOMER, BENEFICIARY, "Mouna", "Alaoui", RIB,
                new BigDecimal(amount), "MAD", "Rent", TransferType.NORMAL, REQUESTED_AT);
    }

    private TransferRequestedEvent requested() {
        return new TransferRequestedEvent(
                ID, CUSTOMER, BENEFICIARY, "Mouna", "Alaoui", RIB,
                new BigDecimal("150.00"), "MAD", "Rent", TransferType.NORMAL, REQUESTED_AT);
    }
}
