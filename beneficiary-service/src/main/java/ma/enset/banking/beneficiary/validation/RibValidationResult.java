package ma.enset.banking.beneficiary.validation;

/**
 * @param valid         whether the RIB may be used
 * @param normalizedRib the trimmed 24-digit RIB when valid (or the trimmed input when malformed)
 * @param code          stable machine-readable rejection code, or {@code null} when valid
 * @param message       human-readable rejection reason, or {@code null} when valid
 * @param source        adapter that produced the result (useful in logs/tests)
 */
public record RibValidationResult(
        boolean valid,
        String normalizedRib,
        String code,
        String message,
        String source) {

    public static RibValidationResult valid(String rib, String source) {
        return new RibValidationResult(true, rib, null, null, source);
    }

    public static RibValidationResult invalid(String rib, String code, String message, String source) {
        return new RibValidationResult(false, rib, code, message, source);
    }
}
