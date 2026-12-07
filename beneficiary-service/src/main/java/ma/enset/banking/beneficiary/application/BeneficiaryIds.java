package ma.enset.banking.beneficiary.application;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Deterministic beneficiary ID derived from customer + normalized RIB. This makes
 * concurrent duplicate creation converge on the same aggregate identity, instead of
 * creating two aggregates for the same customer RIB.
 */
public final class BeneficiaryIds {

    private BeneficiaryIds() {
    }

    public static String forCustomerAndRib(String customerId, String normalizedRib) {
        String naturalKey = customerId + "|" + normalizedRib;
        return UUID.nameUUIDFromBytes(naturalKey.getBytes(StandardCharsets.UTF_8)).toString();
    }
}
