package ma.enset.banking.common.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Shared JWT configuration. Secrets must be supplied through environment variables;
 * the secret is intentionally mandatory and has no committed default.
 */
@ConfigurationProperties(prefix = "banking.jwt")
public class JwtProperties {

    /** HS256 signing secret, at least 32 bytes of entropy. */
    private String secret;
    private String issuer = "banking-transfers-poc";
    private long ttlSeconds = 3600;

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public String getIssuer() {
        return issuer;
    }

    public void setIssuer(String issuer) {
        this.issuer = issuer;
    }

    public long getTtlSeconds() {
        return ttlSeconds;
    }

    public void setTtlSeconds(long ttlSeconds) {
        this.ttlSeconds = ttlSeconds;
    }
}
