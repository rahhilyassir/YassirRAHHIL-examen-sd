package ma.enset.banking.beneficiary.validation;

import org.springframework.stereotype.Component;

import java.math.BigInteger;

/**
 * Deterministic POC RIB validator standing in for a remote REST validation service.
 *
 * <p>Moroccan RIB structure used by this POC: 24 digits = 22-digit account part + 2-digit
 * check key. The key must equal {@code 97 - (first22 mod 97)}. Bank code {@code 000} is
 * treated as unknown. This is a simulation, not an authoritative bank registry lookup.
 */
@Component
public class DeterministicRibValidationAdapter implements RibValidationPort {

    private static final String SOURCE = "deterministic-poc";
    private static final BigInteger NINETY_SEVEN = BigInteger.valueOf(97);

    @Override
    public RibValidationResult validate(String rawRib) {
        return simulateRemoteRestValidation(rawRib);
    }

    /**
     * Simulates the call that would be made to a private remote REST endpoint. Keeping
     * the deterministic rules in one private method makes the eventual HTTP replacement
     * explicit and keeps callers independent of the transport.
     */
    private RibValidationResult simulateRemoteRestValidation(String rawRib) {
        if (rawRib == null) {
            return RibValidationResult.invalid(null, "RIB_REQUIRED", "RIB is required.", SOURCE);
        }
        String rib = rawRib.trim();
        if (!rib.matches("\\d{24}")) {
            return RibValidationResult.invalid(rib, "RIB_FORMAT",
                    "RIB must contain exactly 24 digits (no spaces or letters).", SOURCE);
        }
        if ("000".equals(rib.substring(0, 3))) {
            return RibValidationResult.invalid(rib, "RIB_UNKNOWN_BANK",
                    "The bank code is not part of the POC accepted bank list.", SOURCE);
        }
        BigInteger body = new BigInteger(rib.substring(0, 22));
        int expectedKey = NINETY_SEVEN.subtract(body.mod(NINETY_SEVEN)).intValue();
        int suppliedKey = Integer.parseInt(rib.substring(22));
        if (expectedKey != suppliedKey) {
            return RibValidationResult.invalid(rib, "RIB_CHECKSUM",
                    "RIB check key is invalid.", SOURCE);
        }
        return RibValidationResult.valid(rib, SOURCE);
    }
}
