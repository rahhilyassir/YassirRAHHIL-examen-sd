package ma.enset.banking.transfer.api.dto;

import jakarta.validation.constraints.Size;

public record TransferActionRequest(
        @Size(max = 255, message = "Reason must not exceed 255 characters.")
        String reason) {
}
