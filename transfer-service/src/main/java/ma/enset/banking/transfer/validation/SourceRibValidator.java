package ma.enset.banking.transfer.validation;

import org.springframework.stereotype.Component;

import java.math.BigInteger;

/**
 * Deterministic POC source-account RIB validation (24 digits, bank code not 000,
 * check key = 97 - first22 mod 97). A real account service would replace this.
 */
@Component
public class SourceRibValidator {

    private static final BigInteger NINETY_SEVEN = BigInteger.valueOf(97);

    public RibCheck validate(String rawRib) {
        if (rawRib == null) {
            return new RibCheck(false, null, "SOURCE_RIB_REQUIRED", "Source account RIB is required.");
        }
        String rib = rawRib.trim();
        if (!rib.matches("\\d{24}")) {
            return new RibCheck(false, rib, "SOURCE_RIB_FORMAT",
                    "Source account RIB must contain exactly 24 digits.");
        }
        if ("000".equals(rib.substring(0, 3))) {
            return new RibCheck(false, rib, "SOURCE_RIB_UNKNOWN_BANK",
                    "The source account bank code is not accepted by the POC.");
        }
        BigInteger body = new BigInteger(rib.substring(0, 22));
        int expectedKey = NINETY_SEVEN.subtract(body.mod(NINETY_SEVEN)).intValue();
        if (expectedKey != Integer.parseInt(rib.substring(22))) {
            return new RibCheck(false, rib, "SOURCE_RIB_CHECKSUM", "Source account RIB check key is invalid.");
        }
        return new RibCheck(true, rib, null, null);
    }

    public record RibCheck(boolean valid, String normalizedRib, String code, String message) {
    }
}
