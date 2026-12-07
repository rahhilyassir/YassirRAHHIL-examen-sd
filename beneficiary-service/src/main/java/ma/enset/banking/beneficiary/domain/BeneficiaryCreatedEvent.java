package ma.enset.banking.beneficiary.domain;

import java.time.Instant;

/**
 * Source-of-truth fact that a beneficiary was created. The RIB is required to rebuild
 * the aggregate and the read model; no credentials or unrelated personal data are stored.
 */
public record BeneficiaryCreatedEvent(
        String beneficiaryId,
        String customerId,
        String firstName,
        String lastName,
        String rib,
        PersonType personType,
        Instant createdAt) {
}
