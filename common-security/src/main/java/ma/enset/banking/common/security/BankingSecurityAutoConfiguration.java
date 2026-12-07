package ma.enset.banking.common.security;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/**
 * Servlet-free security contracts available to both servlet services and the reactive
 * gateway. Servlet-only beans live in {@link BankingServletSecurityAutoConfiguration}.
 */
@AutoConfiguration
@EnableConfigurationProperties(JwtProperties.class)
public class BankingSecurityAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public JwtTokenService jwtTokenService(JwtProperties properties) {
        return new JwtTokenService(properties);
    }
}
