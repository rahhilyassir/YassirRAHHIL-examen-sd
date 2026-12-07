package ma.enset.banking.common.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Access to the verified caller. Controllers normally use {@code @AuthenticationPrincipal};
 * this helper exists for application services that run behind the web layer.
 */
public final class CurrentCustomer {

    private CurrentCustomer() {
    }

    public static AuthenticatedCustomer require() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedCustomer customer) {
            return customer;
        }
        throw new IllegalStateException("No authenticated customer in the security context");
    }

    public static String requireId() {
        return require().customerId();
    }
}
