package ma.enset.banking.beneficiary.domain;

import java.time.Instant;

public record BeneficiaryDeactivatedEvent(
        String beneficiaryId,
        String customerId,
        Instant deactivatedAt) {
}
