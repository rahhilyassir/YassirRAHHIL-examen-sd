package ma.enset.banking.transfer.account;

import java.math.BigDecimal;

/**
 * Port for the simulated account-balance service. A real bank account service can
 * replace the POC adapter without changing the transfer orchestration.
 */
public interface AccountBalancePort {

    BalanceCheck check(String sourceAccountRib, BigDecimal amount);

    BigDecimal simulatedAvailableBalance(String sourceAccountRib);

    record BalanceCheck(boolean sufficient, BigDecimal availableBalance, String currency) {
    }
}
