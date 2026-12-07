package ma.enset.banking.transfer.domain;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.time.Instant;

/**
 * Privileged operator rejection. The API layer enforces the OPERATOR authority; the
 * aggregate enforces the state machine and records the actor for audit.
 */
public record RejectTransferCommand(
        @TargetAggregateIdentifier String transferId,
        String actorCustomerId,
        String reason,
        Instant rejectedAt) {
}
