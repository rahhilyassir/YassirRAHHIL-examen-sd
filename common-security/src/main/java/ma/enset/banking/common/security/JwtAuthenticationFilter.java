package ma.enset.banking.common.security;

import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Verifies Bearer tokens on every request. Invalid tokens fail closed with 401; the
 * customer id is taken only from the verified token subject.
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER = "Bearer ";

    private final JwtTokenService tokenService;
    private final AuthenticationEntryPoint entryPoint;

    public JwtAuthenticationFilter(JwtTokenService tokenService, AuthenticationEntryPoint entryPoint) {
        this.tokenService = tokenService;
        this.entryPoint = entryPoint;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith(BEARER)) {
            chain.doFilter(request, response);
            return;
        }

        String token = header.substring(BEARER.length()).trim();
        try {
            AuthenticatedCustomer customer = tokenService.verify(token);
            List<SimpleGrantedAuthority> authorities = customer.roles().stream()
                    .map(role -> new SimpleGrantedAuthority(
                            role.startsWith(JwtTokenService.ROLE_PREFIX) ? role : JwtTokenService.ROLE_PREFIX + role))
                    .toList();
            var authentication = new UsernamePasswordAuthenticationToken(customer, token, authorities);
            SecurityContextHolder.getContext().setAuthentication(authentication);
            chain.doFilter(request, response);
        } catch (JwtException | IllegalArgumentException ex) {
            SecurityContextHolder.clearContext();
            entryPoint.commence(request, response,
                    new org.springframework.security.authentication.BadCredentialsException("Invalid or expired token", ex));
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
