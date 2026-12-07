package ma.enset.banking.transfer.api.dto;

import ma.enset.banking.transfer.domain.TransferStatus;
import ma.enset.banking.transfer.domain.TransferType;
import ma.enset.banking.transfer.projection.TransferView;

import java.math.BigDecimal;
import java.time.Instant;

public record TransferResponse(
        String id,
        String customerId,
        String beneficiaryId,
        String beneficiaryFirstName,
        String beneficiaryLastName,
        String sourceAccountRib,
        BigDecimal amount,
        String currency,
        String description,
        TransferType type,
        TransferStatus status,
        Instant requestedAt,
        Instant executedAt,
        Instant rejectedAt,
        Instant canceledAt,
        String reason,
        Instant updatedAt) {

    public static TransferResponse from(TransferView view) {
        return new TransferResponse(
                view.getId(),
                view.getCustomerId(),
                view.getBeneficiaryId(),
                view.getBeneficiaryFirstName(),
                view.getBeneficiaryLastName(),
                view.getSourceAccountRib(),
                view.getAmount(),
                view.getCurrency(),
                view.getDescription(),
                view.getType(),
                view.getStatus(),
                view.getRequestedAt(),
                view.getExecutedAt(),
                view.getRejectedAt(),
                view.getCanceledAt(),
                view.getReason(),
                view.getUpdatedAt());
    }
}
