package ma.enset.banking.transfer.domain;

import java.time.Instant;

public record TransferCanceledEvent(
        String transferId,
        String customerId,
        String actorCustomerId,
        String reason,
        Instant canceledAt) {
}
