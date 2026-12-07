package ma.enset.banking.common.security;

import java.util.List;
import java.util.Objects;

/**
 * Verified caller identity. Only this object may be used to decide data ownership;
 * customer identifiers from request bodies or query parameters are untrusted.
 */
public record AuthenticatedCustomer(String customerId, String displayName, List<String> roles) {

    public AuthenticatedCustomer {
        Objects.requireNonNull(customerId, "customerId");
        displayName = displayName == null || displayName.isBlank() ? customerId : displayName;
        roles = roles == null ? List.of() : List.copyOf(roles);
    }

    public boolean hasRole(String role) {
        return roles.contains(role);
    }
}
