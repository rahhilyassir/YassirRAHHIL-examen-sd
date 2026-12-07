package ma.enset.banking.transfer.config;

import ma.enset.banking.transfer.account.DemoAccountProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(DemoAccountProperties.class)
public class TransferConfiguration {
}
