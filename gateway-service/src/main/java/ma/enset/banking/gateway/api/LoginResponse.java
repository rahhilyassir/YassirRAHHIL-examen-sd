package ma.enset.banking.gateway.api;

import java.time.Instant;
import java.util.List;

public record LoginResponse(
        String accessToken,
        String tokenType,
        long expiresInSeconds,
        Instant expiresAt,
        CustomerView customer) {

    public record CustomerView(String id, String displayName, List<String> roles) {
    }
}
