package ma.enset.banking.common.error;

/**
 * Domain/business failure with a stable machine-readable code. Deliberately free of
 * HTTP classes so aggregates and domain services can throw it. The shared REST advice
 * translates {@link Kind} to an HTTP status.
 */
public class BusinessRuleException extends RuntimeException {

    public enum Kind {
        VALIDATION,
        NOT_FOUND,
        CONFLICT,
        FORBIDDEN,
        UNPROCESSABLE
    }

    private final String code;
    private final Kind kind;

    public BusinessRuleException(String code, String message, Kind kind) {
        super(message);
        this.code = code;
        this.kind = kind;
    }

    public BusinessRuleException(String code, String message, Kind kind, Throwable cause) {
        super(message, cause);
        this.code = code;
        this.kind = kind;
    }

    public String getCode() {
        return code;
    }

    public Kind getKind() {
        return kind;
    }

    public static BusinessRuleException validation(String code, String message) {
        return new BusinessRuleException(code, message, Kind.VALIDATION);
    }

    public static BusinessRuleException notFound(String code, String message) {
        return new BusinessRuleException(code, message, Kind.NOT_FOUND);
    }

    public static BusinessRuleException conflict(String code, String message) {
        return new BusinessRuleException(code, message, Kind.CONFLICT);
    }

    public static BusinessRuleException forbidden(String code, String message) {
        return new BusinessRuleException(code, message, Kind.FORBIDDEN);
    }

    public static BusinessRuleException unprocessable(String code, String message) {
        return new BusinessRuleException(code, message, Kind.UNPROCESSABLE);
    }
}
