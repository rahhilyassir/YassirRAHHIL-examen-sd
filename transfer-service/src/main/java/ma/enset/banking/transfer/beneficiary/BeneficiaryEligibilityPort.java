package ma.enset.banking.transfer.beneficiary;

/**
 * Inter-service query contract: the caller's JWT is forwarded so the beneficiary
 * service remains the authority on customer ownership and eligibility.
 */
public interface BeneficiaryEligibilityPort {

    BeneficiarySnapshot requireEligible(String beneficiaryId, String authorizationHeader);
}
