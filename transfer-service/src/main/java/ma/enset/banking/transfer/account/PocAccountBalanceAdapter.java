package ma.enset.banking.transfer.account;

import ma.enset.banking.transfer.validation.SourceRibValidator;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Clearly-simulated balance adapter. It does not contact a bank.
 *
 * <p>Deterministic POC rule: if the last four RIB digits are below 500 the simulated
 * balance is 50.00 MAD (used to demonstrate insufficient-balance rejection); otherwise
 * the balance is 5,000.00 + last four digits MAD.
 */
@Component
public class PocAccountBalanceAdapter implements AccountBalancePort {

    private final SourceRibValidator ribValidator;

    public PocAccountBalanceAdapter(SourceRibValidator ribValidator) {
        this.ribValidator = ribValidator;
    }

    @Override
    public BalanceCheck check(String sourceAccountRib, BigDecimal amount) {
        String rib = ribValidator.validate(sourceAccountRib).normalizedRib();
        BigDecimal available = simulatedAvailableBalance(rib);
        return new BalanceCheck(available.compareTo(amount) >= 0, available, "MAD");
    }

    @Override
    public BigDecimal simulatedAvailableBalance(String sourceAccountRib) {
        SourceRibValidator.RibCheck check = ribValidator.validate(sourceAccountRib);
        if (!check.valid()) {
            return BigDecimal.ZERO.setScale(2);
        }
        int lastFour = Integer.parseInt(check.normalizedRib().substring(20));
        if (lastFour < 500) {
            return new BigDecimal("50.00");
        }
        return BigDecimal.valueOf(5_000L + lastFour).setScale(2);
    }
}
