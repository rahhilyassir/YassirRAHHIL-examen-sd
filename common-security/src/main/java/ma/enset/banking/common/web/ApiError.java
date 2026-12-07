package ma.enset.banking.common.web;

import java.time.Instant;
import java.util.Map;

/**
 * Single error envelope for every service and the gateway.
 */
public record ApiError(
        Instant timestamp,
        int status,
        String error,
        String code,
        String message,
        String path,
        String correlationId,
        Map<String, Object> details) {

    public ApiError {
        details = details == null ? Map.of() : Map.copyOf(details);
    }
}
