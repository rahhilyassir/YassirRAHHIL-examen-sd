package ma.enset.banking.gateway.auth;

import ma.enset.banking.common.security.JwtTokenService;
import ma.enset.banking.gateway.api.LoginRequest;
import ma.enset.banking.gateway.api.LoginResponse;
import ma.enset.banking.gateway.config.DemoUserProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Clearly isolated local demo identity issuer. It is not a production identity
 * provider; passwords come only from environment-backed configuration.
 */
@Service
public class DemoAuthService {

    private static final Logger log = LoggerFactory.getLogger(DemoAuthService.class);

    private final JwtTokenService tokenService;
    private final PasswordEncoder passwordEncoder;
    private final Map<String, RegisteredUser> users;

    public DemoAuthService(DemoUserProperties properties,
                           JwtTokenService tokenService,
                           PasswordEncoder passwordEncoder) {
        this.tokenService = tokenService;
        this.passwordEncoder = passwordEncoder;
        this.users = register(properties);
        if (users.isEmpty()) {
            log.warn("No demo users are configured; /api/auth/login will reject every attempt.");
        }
    }

    public LoginResponse login(LoginRequest request) {
        RegisteredUser registered = users.get(request.username());
        String hash = registered == null ? passwordEncoder.encode("dummy-timing-password") : registered.hash;
        boolean matches = passwordEncoder.matches(request.password(), hash);
        if (registered == null || !matches) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password.");
        }
        DemoUserProperties.DemoUser user = registered.user;
        JwtTokenService.IssuedToken issued = tokenService.issue(
                user.getCustomerId(), user.getDisplayName(), user.getRoles());
        return new LoginResponse(
                issued.token(),
                "Bearer",
                tokenService.ttlSeconds(),
                issued.expiresAt(),
                new LoginResponse.CustomerView(user.getCustomerId(), user.getDisplayName(), user.getRoles()));
    }

    private Map<String, RegisteredUser> register(DemoUserProperties properties) {
        Map<String, RegisteredUser> registered = new LinkedHashMap<>();
        for (DemoUserProperties.DemoUser user : properties.getUsers()) {
            if (isBlank(user.getUsername()) || isBlank(user.getPassword())
                    || isBlank(user.getCustomerId()) || user.getRoles() == null || user.getRoles().isEmpty()) {
                throw new IllegalStateException(
                        "Every banking.demo.users entry needs username, password, customer-id and roles. "
                                + "Set the DEMO_*_PASSWORD environment variables.");
            }
            if (registered.putIfAbsent(user.getUsername(),
                    new RegisteredUser(user, passwordEncoder.encode(user.getPassword()))) != null) {
                throw new IllegalStateException("Duplicate demo username: " + user.getUsername());
            }
            List<String> roles = user.getRoles();
            if (roles.stream().anyMatch(role -> isBlank(role) || role.contains(" "))) {
                throw new IllegalStateException("Demo roles must be non-blank authority names.");
            }
        }
        return Map.copyOf(registered);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private record RegisteredUser(DemoUserProperties.DemoUser user, String hash) {
    }
}
