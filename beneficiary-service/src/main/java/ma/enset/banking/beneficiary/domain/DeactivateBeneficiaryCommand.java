package ma.enset.banking.beneficiary.domain;

import org.axonframework.modelling.command.TargetAggregateIdentifier;

import java.time.Instant;

public record DeactivateBeneficiaryCommand(
        @TargetAggregateIdentifier String beneficiaryId,
        String customerId,
        Instant deactivatedAt) {
}
