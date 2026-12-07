package ma.enset.banking.beneficiary.domain;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.time.Instant;

public record CreateBeneficiaryCommand(
        @TargetAggregateIdentifier String beneficiaryId,
        String customerId,
        String firstName,
        String lastName,
        String rib,
        PersonType personType,
        Instant createdAt) {
}
