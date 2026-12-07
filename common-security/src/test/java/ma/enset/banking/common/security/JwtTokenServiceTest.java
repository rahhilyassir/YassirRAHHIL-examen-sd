package ma.enset.banking.common.security;

import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtTokenServiceTest {

    private final JwtProperties properties = properties("a-very-long-demo-secret-for-tests-1234567890");

    @Test
    void issuesAndVerifiesTokenWithTrustedClaims() {
        JwtTokenService service = new JwtTokenService(properties);

        JwtTokenService.IssuedToken issued = service.issue("CUST-001", "Demo Customer", List.of("CUSTOMER"));

        AuthenticatedCustomer customer = service.verify(issued.token());
        assertThat(customer.customerId()).isEqualTo("CUST-001");
        assertThat(customer.displayName()).isEqualTo("Demo Customer");
        assertThat(customer.roles()).containsExactly("CUSTOMER");
    }

    @Test
    void rejectsTokenSignedWithAnotherSecret() {
        JwtTokenService issuer = new JwtTokenService(properties);
        JwtTokenService verifier = new JwtTokenService(properties("another-long-secret-that-is-not-the-same-123456"));

        String token = issuer.issue("CUST-001", "Demo", List.of("CUSTOMER")).token();

        assertThatThrownBy(() -> verifier.verify(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsExpiredToken() {
        properties.setTtlSeconds(-1);
        JwtTokenService service = new JwtTokenService(properties);
        String token = service.issue("CUST-001", "Demo", List.of("CUSTOMER")).token();

        assertThatThrownBy(() -> service.verify(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void refusesWeakSecret() {
        JwtProperties weak = properties("too-short");

        assertThatThrownBy(() -> new JwtTokenService(weak))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("at least 32");
    }

    private static JwtProperties properties(String secret) {
        JwtProperties properties = new JwtProperties();
        properties.setSecret(secret);
        properties.setIssuer("banking-transfers-poc");
        properties.setTtlSeconds(3600);
        return properties;
    }
}
