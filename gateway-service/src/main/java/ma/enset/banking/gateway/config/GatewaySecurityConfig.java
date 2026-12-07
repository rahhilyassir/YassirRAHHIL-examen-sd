package ma.enset.banking.gateway.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import ma.enset.banking.common.security.JwtTokenService;
import ma.enset.banking.gateway.web.CorrelationIdWebFilter;
import ma.enset.banking.gateway.web.ReactiveAccessDeniedHandler;
import ma.enset.banking.gateway.web.ReactiveJwtEntryPoint;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.ReactiveAuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.SecurityWebFiltersOrder;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.authentication.AuthenticationWebFilter;
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;
import reactor.core.publisher.Mono;

import java.util.List;

@Configuration
@EnableWebFluxSecurity
@EnableConfigurationProperties({DemoUserProperties.class, CorsProperties.class})
public class GatewaySecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public ReactiveJwtEntryPoint reactiveJwtEntryPoint(ObjectMapper objectMapper) {
        return new ReactiveJwtEntryPoint(objectMapper);
    }

    @Bean
    public ReactiveAccessDeniedHandler reactiveAccessDeniedHandler(ObjectMapper objectMapper) {
        return new ReactiveAccessDeniedHandler(objectMapper);
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(CorsProperties properties) {
        if (properties.getAllowedOrigins().isEmpty()) {
            throw new IllegalStateException(
                    "banking.cors.allowed-origins must list the local frontend origins.");
        }
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(properties.getAllowedOrigins());
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of(
                "Authorization", "Content-Type", "Idempotency-Key", "X-Correlation-Id", "Accept"));
        configuration.setExposedHeaders(List.of(
                "X-Correlation-Id", "Location", "X-Projection-Available", "Idempotent-Replay"));
        configuration.setAllowCredentials(false);
        configuration.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }

    @Bean
    public SecurityWebFilterChain securityWebFilterChain(
            ServerHttpSecurity http,
            JwtTokenService jwtTokenService,
            ReactiveJwtEntryPoint entryPoint,
            ReactiveAccessDeniedHandler accessDeniedHandler) {

        AuthenticationWebFilter jwtFilter = jwtFilter(jwtTokenService, entryPoint);

        http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .logout(ServerHttpSecurity.LogoutSpec::disable)
                .cors(Customizer.withDefaults())
                .authorizeExchange(exchanges -> exchanges
                        .pathMatchers(HttpMethod.OPTIONS).permitAll()
                        .pathMatchers("/api/auth/login", "/actuator/health/**", "/actuator/info").permitAll()
                        .pathMatchers("/api/**", "/mcp", "/mcp/**").authenticated()
                        .anyExchange().denyAll())
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .addFilterAt(jwtFilter, SecurityWebFiltersOrder.AUTHENTICATION);
        return http.build();
    }

    private AuthenticationWebFilter jwtFilter(JwtTokenService tokenService, ReactiveJwtEntryPoint entryPoint) {
        ReactiveAuthenticationManager manager = authentication -> Mono.just(authentication);
        AuthenticationWebFilter filter = new AuthenticationWebFilter(manager);
        filter.setSecurityContextRepository(NoOpServerSecurityContextRepository.getInstance());
        filter.setServerAuthenticationConverter(exchange -> {
            String header = exchange.getRequest().getHeaders().getFirst("Authorization");
            if (header == null || !header.startsWith("Bearer ")) {
                return Mono.empty();
            }
            try {
                var customer = tokenService.verify(header.substring(7).trim());
                var authorities = customer.roles().stream()
                        .map(role -> new SimpleGrantedAuthority(
                                role.startsWith(JwtTokenService.ROLE_PREFIX)
                                        ? role
                                        : JwtTokenService.ROLE_PREFIX + role))
                        .toList();
                return Mono.just(new UsernamePasswordAuthenticationToken(customer, null, authorities));
            } catch (RuntimeException ex) {
                return Mono.error(new BadCredentialsException("Invalid or expired token", ex));
            }
        });
        filter.setAuthenticationFailureHandler((exchange, failure) ->
                entryPoint.commence(exchange.getExchange(), failure));
        return filter;
    }
}
