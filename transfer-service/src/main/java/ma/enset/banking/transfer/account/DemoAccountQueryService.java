package ma.enset.banking.transfer.account;

import ma.enset.banking.transfer.validation.SourceRibValidator;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

@Service
public class DemoAccountQueryService {

    private final DemoAccountProperties properties;
    private final AccountBalancePort balancePort;
    private final SourceRibValidator ribValidator;

    public DemoAccountQueryService(DemoAccountProperties properties,
                                   AccountBalancePort balancePort,
                                   SourceRibValidator ribValidator) {
        this.properties = properties;
        this.balancePort = balancePort;
        this.ribValidator = ribValidator;
        validateConfiguredAccounts();
    }

    public List<DemoAccountResponse> list() {
        return properties.getAccounts().stream()
                .map(account -> new DemoAccountResponse(
                        account.rib(),
                        account.label(),
                        balancePort.simulatedAvailableBalance(account.rib()),
                        "MAD",
                        true))
                .toList();
    }

    private void validateConfiguredAccounts() {
        properties.getAccounts().forEach(account -> {
            SourceRibValidator.RibCheck check = ribValidator.validate(account.rib());
            if (!check.valid()) {
                throw new IllegalStateException("Invalid demo account RIB in configuration: "
                        + account.label() + " (" + check.code() + ")");
            }
        });
    }

    public record DemoAccountResponse(
            String rib,
            String label,
            BigDecimal simulatedBalance,
            String currency,
            boolean simulated) {
    }
}
