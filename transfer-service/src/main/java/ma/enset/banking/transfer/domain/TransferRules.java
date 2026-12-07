package ma.enset.banking.transfer.domain;

import java.math.BigDecimal;

/**
 * Money and description rules shared by the API/application layer (to avoid external
 * calls for invalid requests) and the aggregate (authoritative enforcement).
 */
public final class TransferRules {

    public static final BigDecimal MINIMUM_AMOUNT_EXCLUSIVE = new BigDecimal("100.00");
    public static final String CURRENCY = "MAD";
    public static final int DESCRIPTION_MAX_LENGTH = 255;
    public static final int REASON_MAX_LENGTH = 255;

    private TransferRules() {
    }

    public static void validateAmount(BigDecimal amount) {
        if (amount == null) {
            throw ma.enset.banking.common.error.BusinessRuleException.validation(
                    "TRANSFER_AMOUNT_REQUIRED", "Transfer amount is required.");
        }
        if (amount.scale() > 2) {
            throw ma.enset.banking.common.error.BusinessRuleException.validation(
                    "TRANSFER_AMOUNT_SCALE", "Amount must have at most 2 decimal places.");
        }
        if (amount.compareTo(MINIMUM_AMOUNT_EXCLUSIVE) <= 0) {
            throw ma.enset.banking.common.error.BusinessRuleException.unprocessable(
                    "TRANSFER_AMOUNT_TOO_LOW",
                    "Transfer amount must be strictly greater than 100.00 MAD.");
        }
    }

    public static void validateCurrency(String currency) {
        if (!CURRENCY.equals(currency)) {
            throw ma.enset.banking.common.error.BusinessRuleException.validation(
                    "TRANSFER_CURRENCY_UNSUPPORTED", "Only MAD transfers are supported.");
        }
    }

    public static String normalizeDescription(String description) {
        if (description == null || description.trim().isEmpty()) {
            throw ma.enset.banking.common.error.BusinessRuleException.validation(
                    "TRANSFER_DESCRIPTION_REQUIRED", "Transfer description is required.");
        }
        String normalized = description.trim();
        if (normalized.length() > DESCRIPTION_MAX_LENGTH) {
            throw ma.enset.banking.common.error.BusinessRuleException.validation(
                    "TRANSFER_DESCRIPTION_TOO_LONG",
                    "Description must not exceed " + DESCRIPTION_MAX_LENGTH + " characters.");
        }
        return normalized;
    }

    public static String normalizeReason(String reason) {
        if (reason == null) {
            return null;
        }
        String normalized = reason.trim();
        if (normalized.length() > REASON_MAX_LENGTH) {
            throw ma.enset.banking.common.error.BusinessRuleException.validation(
                    "TRANSFER_REASON_TOO_LONG",
                    "Reason must not exceed " + REASON_MAX_LENGTH + " characters.");
        }
        return normalized.isEmpty() ? null : normalized;
    }

    public static String requireReason(String reason) {
        String normalized = normalizeReason(reason);
        if (normalized == null) {
            throw ma.enset.banking.common.error.BusinessRuleException.validation(
                    "TRANSFER_REASON_REQUIRED", "A rejection reason is required.");
        }
        return normalized;
    }
}
