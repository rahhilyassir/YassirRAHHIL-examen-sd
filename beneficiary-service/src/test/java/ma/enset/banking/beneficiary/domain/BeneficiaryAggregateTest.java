package ma.enset.banking.beneficiary.domain;

import ma.enset.banking.beneficiary.testsupport.TestRibs;
import ma.enset.banking.common.error.BusinessRuleException;
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class BeneficiaryAggregateTest {

    private static final String ID = "b1e2d3c4-0000-4000-8000-000000000001";
    private static final String CUSTOMER = "CUST-001";
    private static final Instant CREATED_AT = Instant.parse("2026-01-15T10:00:00Z");
    private static final String RIB = TestRibs.unique(100);

    private AggregateTestFixture<BeneficiaryAggregate> fixture;

    @BeforeEach
    void setUp() {
        fixture = new AggregateTestFixture<>(BeneficiaryAggregate.class);
    }

    @Test
    void createsBeneficiaryAndAppliesEvent() {
        CreateBeneficiaryCommand command = new CreateBeneficiaryCommand(
                ID, CUSTOMER, "  Yassir ", "Rahhil", RIB, PersonType.INDIVIDUAL, CREATED_AT);

        fixture.givenNoPriorActivity()
                .when(command)
                .expectEvents(new BeneficiaryCreatedEvent(
                        ID, CUSTOMER, "Yassir", "Rahhil", RIB, PersonType.INDIVIDUAL, CREATED_AT));
    }

    @Test
    void deactivatesAnActiveBeneficiary() {
        Instant deactivatedAt = Instant.parse("2026-02-01T12:00:00Z");

        fixture.given(created())
                .when(new DeactivateBeneficiaryCommand(ID, CUSTOMER, deactivatedAt))
                .expectEvents(new BeneficiaryDeactivatedEvent(ID, CUSTOMER, deactivatedAt));
    }

    @Test
    void rejectsSecondDeactivation() {
        Instant deactivatedAt = Instant.parse("2026-02-01T12:00:00Z");

        fixture.given(created(), new BeneficiaryDeactivatedEvent(ID, CUSTOMER, deactivatedAt))
                .when(new DeactivateBeneficiaryCommand(ID, CUSTOMER, deactivatedAt.plusSeconds(5)))
                .expectException(BusinessRuleException.class)
                .expectExceptionMessage("This beneficiary is already inactive.");
    }

    @Test
    void rejectsDeactivationByAnotherCustomer() {
        fixture.given(created())
                .when(new DeactivateBeneficiaryCommand(ID, "CUST-002", Instant.now()))
                .expectException(BusinessRuleException.class)
                .expectExceptionMessage("Beneficiary not found.");
    }

    @Test
    void rejectsMissingFirstName() {
        fixture.givenNoPriorActivity()
                .when(new CreateBeneficiaryCommand(
                        ID, CUSTOMER, "  ", "Rahhil", RIB, PersonType.INDIVIDUAL, CREATED_AT))
                .expectException(BusinessRuleException.class);
    }

    @Test
    void rejectsMalformedRibAtDomainLevel() {
        fixture.givenNoPriorActivity()
                .when(new CreateBeneficiaryCommand(
                        ID, CUSTOMER, "Yassir", "Rahhil", "123", PersonType.INDIVIDUAL, CREATED_AT))
                .expectException(BusinessRuleException.class);
    }

    @Test
    void aggregateStateCanBeRebuiltFromEvents() {
        fixture.given(created(), new BeneficiaryDeactivatedEvent(
                        ID, CUSTOMER, Instant.parse("2026-02-01T12:00:00Z")))
                .when(new DeactivateBeneficiaryCommand(ID, CUSTOMER, Instant.now()))
                .expectException(BusinessRuleException.class);
    }

    private static BeneficiaryCreatedEvent created() {
        return new BeneficiaryCreatedEvent(
                ID, CUSTOMER, "Yassir", "Rahhil", RIB, PersonType.INDIVIDUAL, CREATED_AT);
    }
}
