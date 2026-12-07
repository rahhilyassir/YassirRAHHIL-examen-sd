package ma.enset.banking.common.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import ma.enset.banking.common.web.CorrelationIdFilter;
import ma.enset.banking.common.web.RestExceptionHandler;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;

/**
 * Servlet-only security/error beans. Kept separate so the reactive gateway never has to
 * load jakarta.servlet classes.
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass(name = "jakarta.servlet.Filter")
public class BankingServletSecurityAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public BankingAuthenticationEntryPoint bankingAuthenticationEntryPoint(ObjectMapper objectMapper) {
        return new BankingAuthenticationEntryPoint(objectMapper);
    }

    @Bean
    @ConditionalOnMissingBean
    public BankingAccessDeniedHandler bankingAccessDeniedHandler(ObjectMapper objectMapper) {
        return new BankingAccessDeniedHandler(objectMapper);
    }

    @Bean
    @ConditionalOnMissingBean
    public RestExceptionHandler restExceptionHandler() {
        return new RestExceptionHandler();
    }

    @Bean
    public FilterRegistrationBean<CorrelationIdFilter> correlationIdFilter() {
        FilterRegistrationBean<CorrelationIdFilter> registration = new FilterRegistrationBean<>(new CorrelationIdFilter());
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
    }
}
