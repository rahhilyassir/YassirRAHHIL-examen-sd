package ma.enset.banking.transfer.domain;

import java.time.Instant;

public record TransferExecutedEvent(
        String transferId,
        String customerId,
        String actorCustomerId,
        Instant executedAt) {
}
