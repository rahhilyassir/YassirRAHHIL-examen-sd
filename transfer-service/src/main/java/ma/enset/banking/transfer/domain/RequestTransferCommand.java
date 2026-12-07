package ma.enset.banking.transfer.domain;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.math.BigDecimal;
import java.time.Instant;

public record RequestTransferCommand(
        @TargetAggregateIdentifier String transferId,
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
