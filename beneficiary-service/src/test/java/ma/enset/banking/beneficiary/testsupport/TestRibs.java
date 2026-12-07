package ma.enset.banking.beneficiary.testsupport;

import java.math.BigInteger;

public final class TestRibs {

    private static final BigInteger NINETY_SEVEN = BigInteger.valueOf(97);
    private static final String BODY_PREFIX = "011780000012345";

    private TestRibs() {
    }

    public static String valid(String body22) {
        if (!body22.matches("\\d{22}")) {
            throw new IllegalArgumentException("body must have 22 digits");
        }
        int key = 97 - new BigInteger(body22).mod(NINETY_SEVEN).intValue();
        return body22 + String.format("%02d", key);
    }

    /**
     * Produces a unique, checksum-valid RIB for a sequence number.
     */
    public static String unique(int sequence) {
        return valid(BODY_PREFIX + String.format("%07d", Math.abs(sequence)));
    }

    public static String withBadChecksum(String body22) {
        String valid = valid(body22);
        int badKey = (Integer.parseInt(valid.substring(22)) + 1) % 100;
        return body22 + String.format("%02d", badKey);
    }
}
