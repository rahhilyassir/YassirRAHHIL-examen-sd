package ma.enset.banking.common.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;

/**
 * Issues and verifies the POC HS256 demo tokens. Every service verifies tokens
 * independently; the gateway is not trusted as the only security boundary.
 */
public class JwtTokenService {

    public static final String CLAIM_NAME = "name";
    public static final String CLAIM_ROLES = "roles";
    public static final String ROLE_PREFIX = "ROLE_";

    private final JwtProperties properties;
    private final SecretKey key;

    public JwtTokenService(JwtProperties properties) {
        this.properties = properties;
        String secret = properties.getSecret();
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException(
                    "banking.jwt.secret must be configured with at least 32 UTF-8 bytes; "
                            + "set the JWT_SECRET environment variable.");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public IssuedToken issue(String customerId, String displayName, List<String> roles) {
        Instant now = Instant.now();
        Instant expiresAt = now.plusSeconds(properties.getTtlSeconds());
        String token = Jwts.builder()
                .subject(customerId)
                .issuer(properties.getIssuer())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .claim(CLAIM_NAME, displayName)
                .claim(CLAIM_ROLES, roles)
                .signWith(key, Jwts.SIG.HS256)
                .compact();
        return new IssuedToken(token, expiresAt);
    }

    public AuthenticatedCustomer verify(String token) throws JwtException {
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .requireIssuer(properties.getIssuer())
                .build()
                .parseSignedClaims(token)
                .getPayload();

        if (claims.getSubject() == null || claims.getSubject().isBlank()) {
            throw new JwtException("Token is missing a subject");
        }
        Object rawRoles = claims.get(CLAIM_ROLES);
        List<String> roles = rawRoles instanceof List<?> list
                ? list.stream().map(String::valueOf).toList()
                : List.of();
        return new AuthenticatedCustomer(claims.getSubject(), claims.get(CLAIM_NAME, String.class), roles);
    }

    public long ttlSeconds() {
        return properties.getTtlSeconds();
    }

    public record IssuedToken(String token, Instant expiresAt) {
    }
}
