package ma.enset.banking.transfer.domain;

import java.math.BigDecimal;
import java.time.Instant;

public record TransferRequestedEvent(
        String transferId,
        String customerId,
        String beneficiaryId,
        String beneficiaryFirstName,
        String beneficiaryLastName,
        String sourceAccountRib,
        BigDecimal amount,
        String currency,
        String description,
        TransferType type,
        Instant requestedAt) {
}
