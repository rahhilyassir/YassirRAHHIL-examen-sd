package ma.enset.banking.transfer.domain;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.time.Instant;

public record ExecuteTransferCommand(
        @TargetAggregateIdentifier String transferId,
        String customerId,
        Instant executedAt) {
}
