package ma.enset.banking.beneficiary.validation;

/**
 * Port for RIB validation. The POC implementation is deterministic and local; a real
 * HTTP adapter can replace it without touching the domain or application services.
 */
public interface RibValidationPort {

    RibValidationResult validate(String rib);
}
