package ma.enset.banking.transfer.domain;

import ma.enset.banking.common.error.BusinessRuleException;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.AggregateIdentifier;
import org.axonframework.modelling.command.AggregateLifecycle;
import org.axonframework.spring.stereotype.Aggregate;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Event-sourced transfer aggregate.
 *
 * <p>Terminal-state idempotency: issuing the same terminal command again (execute an
 * EXECUTED transfer, cancel a CANCELED one, reject a REJECTED one) is a no-op and emits
 * no duplicate event. Any other transition out of a terminal state is rejected.
 */
@Aggregate
public class TransferAggregate {

    @AggregateIdentifier
    private String transferId;
    private String customerId;
    private String beneficiaryId;
    private String sourceAccountRib;
    private BigDecimal amount;
    private String currency;
    private String description;
    private TransferType type;
    private TransferStatus status;
    private Instant requestedAt;
    private Instant executedAt;
    private Instant rejectedAt;
    private Instant canceledAt;
    private String reason;

    protected TransferAggregate() {
    }

    @CommandHandler
    public TransferAggregate(RequestTransferCommand command) {
        require(command.transferId() != null && !command.transferId().isBlank(),
                "TRANSFER_ID_REQUIRED", "Transfer identifier is required.");
        require(command.customerId() != null && !command.customerId().isBlank(),
                "TRANSFER_CUSTOMER_REQUIRED", "Customer identity is required.");
        require(command.beneficiaryId() != null && !command.beneficiaryId().isBlank(),
                "TRANSFER_BENEFICIARY_REQUIRED", "Beneficiary is required.");
        String sourceRib = requireRib(command.sourceAccountRib());
        TransferRules.validateAmount(command.amount());
        TransferRules.validateCurrency(command.currency());
        String normalizedDescription = TransferRules.normalizeDescription(command.description());
        if (command.type() == null) {
            throw BusinessRuleException.validation("TRANSFER_TYPE_REQUIRED",
                    "Transfer type must be NORMAL or INSTANT.");
        }
        if (command.beneficiaryFirstName() == null || command.beneficiaryLastName() == null) {
            throw BusinessRuleException.validation("TRANSFER_BENEFICIARY_NAME_REQUIRED",
                    "Beneficiary display name is required.");
        }

        AggregateLifecycle.apply(new TransferRequestedEvent(
                command.transferId(),
                command.customerId(),
                command.beneficiaryId(),
                command.beneficiaryFirstName(),
                command.beneficiaryLastName(),
                sourceRib,
                command.amount(),
                command.currency(),
                normalizedDescription,
                command.type(),
                command.requestedAt() == null ? Instant.now() : command.requestedAt()));
    }

    @CommandHandler
    public void handle(ExecuteTransferCommand command) {
        requireOwner(command.customerId());
        if (status == TransferStatus.EXECUTED) {
            return;
        }
        requirePending("execute");
        AggregateLifecycle.apply(new TransferExecutedEvent(
                transferId, customerId, command.customerId(),
                command.executedAt() == null ? Instant.now() : command.executedAt()));
    }

    @CommandHandler
    public void handle(CancelTransferCommand command) {
        requireOwner(command.customerId());
        if (status == TransferStatus.CANCELED) {
            return;
        }
        requirePending("cancel");
        AggregateLifecycle.apply(new TransferCanceledEvent(
                transferId,
                customerId,
                command.customerId(),
                resolveCancelReason(command.reason()),
                command.canceledAt() == null ? Instant.now() : command.canceledAt()));
    }

    @CommandHandler
    public void handle(RejectTransferCommand command) {
        if (status == TransferStatus.REJECTED) {
            return;
        }
        requirePending("reject");
        AggregateLifecycle.apply(new TransferRejectedEvent(
                transferId,
                customerId,
                command.actorCustomerId(),
                TransferRules.requireReason(command.reason()),
                command.rejectedAt() == null ? Instant.now() : command.rejectedAt()));
    }

    @EventSourcingHandler
    public void on(TransferRequestedEvent event) {
        this.transferId = event.transferId();
        this.customerId = event.customerId();
        this.beneficiaryId = event.beneficiaryId();
        this.sourceAccountRib = event.sourceAccountRib();
        this.amount = event.amount();
        this.currency = event.currency();
        this.description = event.description();
        this.type = event.type();
        this.requestedAt = event.requestedAt();
        this.status = TransferStatus.PENDING;
    }

    @EventSourcingHandler
    public void on(TransferExecutedEvent event) {
        this.status = TransferStatus.EXECUTED;
        this.executedAt = event.executedAt();
    }

    @EventSourcingHandler
    public void on(TransferRejectedEvent event) {
        this.status = TransferStatus.REJECTED;
        this.rejectedAt = event.rejectedAt();
        this.reason = event.reason();
    }

    @EventSourcingHandler
    public void on(TransferCanceledEvent event) {
        this.status = TransferStatus.CANCELED;
        this.canceledAt = event.canceledAt();
        this.reason = event.reason();
    }

    private void requireOwner(String actorCustomerId) {
        if (!customerId.equals(actorCustomerId)) {
            // Hide existence from another customer.
            throw BusinessRuleException.notFound("TRANSFER_NOT_FOUND", "Transfer not found.");
        }
    }

    private void requirePending(String action) {
        if (status != TransferStatus.PENDING) {
            throw BusinessRuleException.conflict("TRANSFER_TERMINAL_STATE",
                    "Cannot " + action + " a transfer in status " + status + ".");
        }
    }

    private static String resolveCancelReason(String reason) {
        String normalized = TransferRules.normalizeReason(reason);
        return normalized == null ? "Canceled by customer" : normalized;
    }

    private static String requireRib(String rib) {
        if (rib == null || !rib.matches("\\d{24}")) {
            throw BusinessRuleException.validation("TRANSFER_SOURCE_RIB_INVALID",
                    "Source account RIB must contain exactly 24 digits.");
        }
        return rib;
    }

    private static void require(boolean condition, String code, String message) {
        if (!condition) {
            throw BusinessRuleException.validation(code, message);
        }
    }
}
