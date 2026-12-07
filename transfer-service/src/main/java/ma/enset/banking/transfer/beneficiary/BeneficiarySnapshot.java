package ma.enset.banking.transfer.beneficiary;

/**
 * Minimal anti-corruption snapshot for the beneficiary read contract. This is a DTO,
 * not another service's persistence entity.
 */
public record BeneficiarySnapshot(
        String id,
        String customerId,
        String firstName,
        String lastName,
        String rib,
        String personType,
        String status) {
}
