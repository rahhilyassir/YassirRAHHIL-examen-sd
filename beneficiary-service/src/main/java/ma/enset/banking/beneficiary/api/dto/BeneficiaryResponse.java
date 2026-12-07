package ma.enset.banking.beneficiary.api.dto;

import ma.enset.banking.beneficiary.domain.BeneficiaryStatus;
import ma.enset.banking.beneficiary.domain.PersonType;
import ma.enset.banking.beneficiary.projection.BeneficiaryView;

import java.time.Instant;

public record BeneficiaryResponse(
        String id,
        String customerId,
        String firstName,
        String lastName,
        String rib,
        PersonType personType,
        BeneficiaryStatus status,
        Instant createdAt,
        Instant updatedAt) {

    public static BeneficiaryResponse from(BeneficiaryView view) {
        return new BeneficiaryResponse(
                view.getId(),
                view.getCustomerId(),
                view.getFirstName(),
                view.getLastName(),
                view.getRib(),
                view.getPersonType(),
                view.getStatus(),
                view.getCreatedAt(),
                view.getUpdatedAt());
    }
}
