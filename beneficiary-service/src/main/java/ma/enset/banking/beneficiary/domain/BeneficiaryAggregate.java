package ma.enset.banking.beneficiary.domain;

import ma.enset.banking.common.error.BusinessRuleException;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.modelling.command.AggregateLifecycle;
import org.axonframework.spring.stereotype.Aggregate;

import java.time.Instant;

/**
 * Event-sourced beneficiary aggregate. The aggregate enforces ownership and lifecycle
 * invariants; its state is rebuilt exclusively from domain events.
 */
@Aggregate
public class BeneficiaryAggregate {

    @AggregateIdentifier
    private String beneficiaryId;
    private String customerId;
    private String firstName;
    private String lastName;
    private String rib;
    private PersonType personType;
    private BeneficiaryStatus status;
    private Instant createdAt;
    private Instant updatedAt;

    protected BeneficiaryAggregate() {
        // Axon requires a no-arg constructor for event-sourced loading.
    }

    @CommandHandler
    public BeneficiaryAggregate(CreateBeneficiaryCommand command) {
        require(command.beneficiaryId() != null && !command.beneficiaryId().isBlank(),
                "BENEFICIARY_ID_REQUIRED", "Beneficiary identifier is required.");
        require(command.customerId() != null && !command.customerId().isBlank(),
                "BENEFICIARY_CUSTOMER_REQUIRED", "Customer identity is required.");
        String normalizedFirstName = requireName(command.firstName(), "BENEFICIARY_FIRST_NAME",
                "First name is required and must not exceed 60 characters.");
        String normalizedLastName = requireName(command.lastName(), "BENEFICIARY_LAST_NAME",
                "Last name is required and must not exceed 60 characters.");
        String normalizedRib = requireRib(command.rib());
        if (command.personType() == null) {
            throw BusinessRuleException.validation("BENEFICIARY_PERSON_TYPE_REQUIRED",
                    "Person type must be INDIVIDUAL or CORPORATE.");
        }
        Instant timestamp = command.createdAt() == null ? Instant.now() : command.createdAt();

        AggregateLifecycle.apply(new BeneficiaryCreatedEvent(
                command.beneficiaryId(),
                command.customerId(),
                normalizedFirstName,
                normalizedLastName,
                normalizedRib,
                command.personType(),
                timestamp));
    }

    @CommandHandler
    public void handle(DeactivateBeneficiaryCommand command) {
        if (!customerId.equals(command.customerId())) {
            // Do not reveal the existence of another customer's beneficiary.
            throw BusinessRuleException.notFound("BENEFICIARY_NOT_FOUND", "Beneficiary not found.");
        }
        if (status == BeneficiaryStatus.INACTIVE) {
            throw BusinessRuleException.conflict("BENEFICIARY_ALREADY_INACTIVE",
                    "This beneficiary is already inactive.");
        }
        if (status != BeneficiaryStatus.ACTIVE) {
            throw BusinessRuleException.conflict("BENEFICIARY_INVALID_STATE",
                    "The beneficiary cannot be deactivated from its current state.");
        }
        AggregateLifecycle.apply(new BeneficiaryDeactivatedEvent(
                beneficiaryId,
                customerId,
                command.deactivatedAt() == null ? Instant.now() : command.deactivatedAt()));
    }

    @EventSourcingHandler
    public void on(BeneficiaryCreatedEvent event) {
        this.beneficiaryId = event.beneficiaryId();
        this.customerId = event.customerId();
        this.firstName = event.firstName();
        this.lastName = event.lastName();
        this.rib = event.rib();
        this.personType = event.personType();
        this.createdAt = event.createdAt();
        this.updatedAt = event.createdAt();
        this.status = BeneficiaryStatus.ACTIVE;
    }

    @EventSourcingHandler
    public void on(BeneficiaryDeactivatedEvent event) {
        this.status = BeneficiaryStatus.INACTIVE;
        this.updatedAt = event.deactivatedAt();
    }

    private static void require(boolean condition, String code, String message) {
        if (!condition) {
            throw BusinessRuleException.validation(code, message);
        }
    }

    private static String requireName(String value, String fieldCode, String message) {
        if (value == null || value.trim().isEmpty() || value.trim().length() > 60) {
            throw BusinessRuleException.validation(fieldCode + "_INVALID", message);
        }
        return value.trim();
    }

    private static String requireRib(String rib) {
        if (rib == null || !rib.matches("\\d{24}")) {
            throw BusinessRuleException.validation("BENEFICIARY_RIB_INVALID",
                    "RIB must contain exactly 24 digits.");
        }
        return rib;
    }
}
