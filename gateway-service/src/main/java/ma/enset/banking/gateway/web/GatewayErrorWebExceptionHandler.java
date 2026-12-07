package ma.enset.banking.gateway.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import ma.enset.banking.common.web.ApiError;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.web.reactive.error.ErrorWebExceptionHandler;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.ServerWebInputException;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Consistent JSON edge errors, including validation failures at the login endpoint and
 * unavailable upstream services. Downstream service errors already use the same shape
 * and pass through untouched.
 */
@Component
@Order(-2)
public class GatewayErrorWebExceptionHandler implements ErrorWebExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GatewayErrorWebExceptionHandler.class);

    private final ObjectMapper objectMapper;

    public GatewayErrorWebExceptionHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable ex) {
        if (exchange.getResponse().isCommitted()) {
            return Mono.error(ex);
        }

        HttpStatus status;
        String code;
        String message;
        Map<String, Object> details = Map.of();

        if (ex instanceof WebExchangeBindException bindException) {
            status = HttpStatus.BAD_REQUEST;
            code = "VALIDATION_ERROR";
            message = "Request validation failed.";
            Map<String, Object> fields = new LinkedHashMap<>();
            for (FieldError fieldError : bindException.getFieldErrors()) {
                fields.putIfAbsent(fieldError.getField(), fieldError.getDefaultMessage());
            }
            details = Map.of("fields", fields);
        } else if (ex instanceof ServerWebInputException) {
            status = HttpStatus.BAD_REQUEST;
            code = "MALFORMED_REQUEST";
            message = "The request body is missing or malformed.";
        } else if (ex instanceof ResponseStatusException statusException) {
            status = HttpStatus.resolve(statusException.getStatusCode().value());
            if (status == null) {
                status = HttpStatus.INTERNAL_SERVER_ERROR;
            }
            code = switch (status) {
                case UNAUTHORIZED -> "UNAUTHORIZED";
                case FORBIDDEN -> "FORBIDDEN";
                case NOT_FOUND -> "NOT_FOUND";
                case BAD_REQUEST -> "BAD_REQUEST";
                case SERVICE_UNAVAILABLE, BAD_GATEWAY, GATEWAY_TIMEOUT -> "UPSTREAM_UNAVAILABLE";
                default -> status.is5xxServerError() ? "UPSTREAM_ERROR" : "REQUEST_ERROR";
            };
            message = switch (status) {
                case UNAUTHORIZED -> "Invalid username or password.";
                case FORBIDDEN -> "You do not have permission to perform this operation.";
                case NOT_FOUND -> "The requested resource does not exist.";
                case BAD_REQUEST -> "The request could not be processed.";
                case SERVICE_UNAVAILABLE, BAD_GATEWAY, GATEWAY_TIMEOUT ->
                        "The requested service is currently unavailable.";
                default -> status.is5xxServerError()
                        ? "An upstream error occurred."
                        : "The request could not be processed.";
            };
        } else {
            status = HttpStatus.INTERNAL_SERVER_ERROR;
            code = "INTERNAL_ERROR";
            message = "An unexpected error occurred.";
        }

        String correlationId = exchange.getAttribute(CorrelationIdWebFilter.ATTRIBUTE);
        if (status.is5xxServerError()) {
            log.error("Gateway error [correlationId={}] handling {} {}",
                    correlationId, exchange.getRequest().getMethod(), exchange.getRequest().getPath(), ex);
            message = message + " Reference: " + correlationId;
        }

        ApiError error = new ApiError(
                Instant.now(), status.value(), status.getReasonPhrase(), code, message,
                exchange.getRequest().getPath().value(), correlationId, details);
        exchange.getResponse().setStatusCode(status);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        try {
            byte[] bytes = objectMapper.writeValueAsBytes(error);
            return exchange.getResponse().writeWith(
                    Mono.just(exchange.getResponse().bufferFactory().wrap(bytes)));
        } catch (Exception serializationFailure) {
            log.error("Could not serialize gateway error response [correlationId={}]", correlationId,
                    serializationFailure);
            return exchange.getResponse().setComplete();
        }
    }
}
