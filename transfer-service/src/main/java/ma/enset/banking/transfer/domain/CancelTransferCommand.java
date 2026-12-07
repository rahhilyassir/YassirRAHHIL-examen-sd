package ma.enset.banking.transfer.domain;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.time.Instant;

public record CancelTransferCommand(
        @TargetAggregateIdentifier String transferId,
        String customerId,
        String reason,
        Instant canceledAt) {
}
