package ma.enset.banking.beneficiary.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import ma.enset.banking.beneficiary.domain.PersonType;

public record CreateBeneficiaryRequest(
        @NotBlank(message = "First name is required.")
        @Size(max = 60, message = "First name must not exceed 60 characters.")
        String firstName,

        @NotBlank(message = "Last name is required.")
        @Size(max = 60, message = "Last name must not exceed 60 characters.")
        String lastName,

        @NotBlank(message = "RIB is required.")
        @Pattern(regexp = "\\d{24}", message = "RIB must contain exactly 24 digits.")
        String rib,

        @NotNull(message = "Person type is required (INDIVIDUAL or CORPORATE).")
        PersonType personType) {
}
