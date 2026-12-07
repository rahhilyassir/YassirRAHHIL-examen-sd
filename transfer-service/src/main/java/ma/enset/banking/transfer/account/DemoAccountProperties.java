package ma.enset.banking.transfer.account;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * Clearly-labelled demo accounts shown in the UI. No real account data is involved.
 */
@ConfigurationProperties(prefix = "banking.demo")
public class DemoAccountProperties {

    private List<DemoAccount> accounts = new ArrayList<>();

    public List<DemoAccount> getAccounts() {
        return accounts;
    }

    public void setAccounts(List<DemoAccount> accounts) {
        this.accounts = accounts == null ? new ArrayList<>() : accounts;
    }

    public record DemoAccount(String rib, String label) {
    }
}
