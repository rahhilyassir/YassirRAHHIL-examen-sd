package ma.enset.banking.transfer.domain;

import java.time.Instant;

public record TransferRejectedEvent(
        String transferId,
        String customerId,
        String actorCustomerId,
        String reason,
        Instant rejectedAt) {
}
