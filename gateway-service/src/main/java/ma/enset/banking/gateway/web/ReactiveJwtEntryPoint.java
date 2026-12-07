package ma.enset.banking.gateway.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import ma.enset.banking.common.web.ApiError;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.server.ServerAuthenticationEntryPoint;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.time.Instant;

public class ReactiveJwtEntryPoint implements ServerAuthenticationEntryPoint {

    private final ObjectMapper objectMapper;

    public ReactiveJwtEntryPoint(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public Mono<Void> commence(ServerWebExchange exchange, AuthenticationException ex) {
        return write(exchange, HttpStatus.UNAUTHORIZED, "UNAUTHORIZED",
                "Authentication is required and the supplied credentials were not accepted.");
    }

    private Mono<Void> write(ServerWebExchange exchange, HttpStatus status, String code, String message) {
        var response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        ApiError error = new ApiError(
                Instant.now(), status.value(), status.getReasonPhrase(), code, message,
                exchange.getRequest().getPath().value(),
                exchange.getAttribute(CorrelationIdWebFilter.ATTRIBUTE),
                null);
        try {
            byte[] bytes = objectMapper.writeValueAsBytes(error);
            return response.writeWith(Mono.just(response.bufferFactory().wrap(bytes)));
        } catch (Exception serializationFailure) {
            return response.setComplete();
        }
    }
}
