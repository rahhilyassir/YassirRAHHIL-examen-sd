package ma.enset.banking.gateway.api;

import jakarta.validation.Valid;
import ma.enset.banking.common.security.AuthenticatedCustomer;
import ma.enset.banking.gateway.auth.DemoAuthService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final DemoAuthService demoAuthService;

    public AuthController(DemoAuthService demoAuthService) {
        this.demoAuthService = demoAuthService;
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return demoAuthService.login(request);
    }

    @GetMapping("/me")
    public MeResponse me(@AuthenticationPrincipal AuthenticatedCustomer customer) {
        return new MeResponse(customer.customerId(), customer.displayName(), customer.roles());
    }

    public record MeResponse(String id, String displayName, List<String> roles) {
    }
}
