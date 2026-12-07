package ma.enset.banking.transfer.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import ma.enset.banking.transfer.domain.TransferType;

import java.math.BigDecimal;

public record CreateTransferRequest(
        @NotBlank(message = "Beneficiary is required.")
        @Size(max = 36, message = "Beneficiary identifier is invalid.")
        String beneficiaryId,

        @NotBlank(message = "Source account RIB is required.")
        @Pattern(regexp = "\\d{24}", message = "Source account RIB must contain exactly 24 digits.")
        String sourceAccountRib,

        @NotNull(message = "Amount is required.")
        @DecimalMin(value = "0.01", message = "Amount must be positive.")
        @Digits(integer = 13, fraction = 2, message = "Amount must have at most 2 decimal places.")
        BigDecimal amount,

        @NotBlank(message = "Description is required.")
        @Size(max = 255, message = "Description must not exceed 255 characters.")
        String description,

        @NotNull(message = "Transfer type is required (NORMAL or INSTANT).")
        TransferType type) {
}
