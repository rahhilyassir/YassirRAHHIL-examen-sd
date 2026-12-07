package ma.enset.banking.transfer.application;

import ma.enset.banking.common.error.BusinessRuleException;
import ma.enset.banking.common.security.AuthenticatedCustomer;
import ma.enset.banking.transfer.account.AccountBalancePort;
import ma.enset.banking.transfer.api.dto.CreateTransferRequest;
import ma.enset.banking.transfer.api.dto.TransferCreateResponse;
import ma.enset.banking.transfer.api.dto.TransferResponse;
import ma.enset.banking.transfer.beneficiary.BeneficiaryEligibilityPort;
import ma.enset.banking.transfer.beneficiary.BeneficiarySnapshot;
import ma.enset.banking.transfer.domain.CancelTransferCommand;
import ma.enset.banking.transfer.domain.ExecuteTransferCommand;
import ma.enset.banking.transfer.domain.RejectTransferCommand;
import ma.enset.banking.transfer.domain.RequestTransferCommand;
import ma.enset.banking.transfer.domain.TransferRules;
import ma.enset.banking.transfer.domain.TransferStatus;
import ma.enset.banking.transfer.idempotency.TransferIdempotencyRecord;
import ma.enset.banking.transfer.idempotency.TransferIdempotencyService;
import ma.enset.banking.transfer.projection.TransferProjectionAwaiter;
import ma.enset.banking.transfer.projection.TransferView;
import ma.enset.banking.transfer.validation.SourceRibValidator;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

@Service
public class TransferApplicationService {

    private static final Logger log = LoggerFactory.getLogger(TransferApplicationService.class);
    private static final Duration PROJECTION_WAIT = Duration.ofSeconds(3);

    private final CommandGateway commandGateway;
    private final BeneficiaryEligibilityPort beneficiaryEligibilityPort;
    private final AccountBalancePort accountBalancePort;
    private final SourceRibValidator sourceRibValidator;
    private final TransferIdempotencyService idempotencyService;
    private final TransferQueryService queryService;
    private final TransferProjectionAwaiter projectionAwaiter;

    public TransferApplicationService(CommandGateway commandGateway,
                                      BeneficiaryEligibilityPort beneficiaryEligibilityPort,
                                      AccountBalancePort accountBalancePort,
                                      SourceRibValidator sourceRibValidator,
                                      TransferIdempotencyService idempotencyService,
                                      TransferQueryService queryService,
                                      TransferProjectionAwaiter projectionAwaiter) {
        this.commandGateway = commandGateway;
        this.beneficiaryEligibilityPort = beneficiaryEligibilityPort;
        this.accountBalancePort = accountBalancePort;
        this.sourceRibValidator = sourceRibValidator;
        this.idempotencyService = idempotencyService;
        this.queryService = queryService;
        this.projectionAwaiter = projectionAwaiter;
    }

    public TransferOperationResult create(CreateTransferRequest request, AuthenticatedCustomer customer,
                                          String authorizationHeader, String rawIdempotencyKey) {
        TransferRules.validateAmount(request.amount());
        SourceRibValidator.RibCheck ribCheck = sourceRibValidator.validate(request.sourceAccountRib());
        if (!ribCheck.valid()) {
            throw BusinessRuleException.validation(ribCheck.code(), ribCheck.message());
        }
        String sourceRib = ribCheck.normalizedRib();
        String customerId = customer.customerId();
        String idempotencyKey = TransferIdempotencyService.validateKey(rawIdempotencyKey);
        String requestHash = requestHash(customerId, request, sourceRib);

        if (idempotencyKey != null) {
            Optional<TransferIdempotencyRecord> existing = idempotencyService.find(customerId, idempotencyKey);
            if (existing.isPresent()) {
                return replay(existing.get(), requestHash);
            }
        }

        BeneficiarySnapshot beneficiary = beneficiaryEligibilityPort.requireEligible(
                request.beneficiaryId(), authorizationHeader);
        if (!customerId.equals(beneficiary.customerId())) {
            throw BusinessRuleException.notFound("BENEFICIARY_NOT_FOUND",
                    "Beneficiary not found or not accessible.");
        }

        AccountBalancePort.BalanceCheck balance = accountBalancePort.check(sourceRib, request.amount());
        if (!balance.sufficient()) {
            throw BusinessRuleException.unprocessable("TRANSFER_INSUFFICIENT_BALANCE",
                    "Simulated available balance (" + balance.availableBalance().toPlainString()
                            + " " + balance.currency() + ") is insufficient for this transfer.");
        }

        String transferId = UUID.randomUUID().toString();
        String idempotencyRecordId = null;
        if (idempotencyKey != null) {
            try {
                idempotencyRecordId = idempotencyService.reserve(
                        customerId, idempotencyKey, transferId, requestHash,
                        beneficiary.firstName(), beneficiary.lastName());
            } catch (DataIntegrityViolationException ex) {
                TransferIdempotencyRecord raced = idempotencyService.find(customerId, idempotencyKey)
                        .orElseThrow(() -> BusinessRuleException.conflict(
                                "IDEMPOTENCY_CONFLICT",
                                "A concurrent request with this idempotency key is being processed."));
                return replay(raced, requestHash);
            }
        }

        String description = TransferRules.normalizeDescription(request.description());
        Instant requestedAt = Instant.now();
        try {
            commandGateway.sendAndWait(new RequestTransferCommand(
                    transferId,
                    customerId,
                    beneficiary.id(),
                    beneficiary.firstName(),
                    beneficiary.lastName(),
                    sourceRib,
                    request.amount().setScale(2),
                    TransferRules.CURRENCY,
                    description,
                    request.type(),
                    requestedAt));
        } catch (RuntimeException ex) {
            release(idempotencyRecordId);
            BusinessRuleException business = findBusinessRule(ex);
            if (business != null) {
                throw business;
            }
            throw ex;
        }

        Optional<TransferView> view = projectionAwaiter.await(transferId, PROJECTION_WAIT);
        TransferResponse response = view.map(TransferResponse::from).orElseGet(() -> fallback(
                transferId, beneficiary, sourceRib, request.amount().setScale(2),
                description, request.type(), TransferStatus.PENDING, requestedAt));
        return new TransferOperationResult(new TransferCreateResponse(response, view.isPresent()), false);
    }

    public TransferResponse execute(String transferId, AuthenticatedCustomer customer) {
        TransferView current = queryService.requireView(customer.customerId(), transferId);
        if (current.getStatus() == TransferStatus.EXECUTED) {
            return TransferResponse.from(current);
        }
        requirePending(current, "execute");
        Instant executedAt = Instant.now();
        send(new ExecuteTransferCommand(transferId, customer.customerId(), executedAt));
        return projectionAwaiter.awaitStatus(transferId, TransferStatus.EXECUTED, PROJECTION_WAIT)
                .map(TransferResponse::from)
                .orElseGet(() -> expected(current, TransferStatus.EXECUTED, executedAt, null));
    }

    public TransferResponse cancel(String transferId, AuthenticatedCustomer customer, String reason) {
        TransferView current = queryService.requireView(customer.customerId(), transferId);
        if (current.getStatus() == TransferStatus.CANCELED) {
            return TransferResponse.from(current);
        }
        requirePending(current, "cancel");
        String normalizedReason = TransferRules.normalizeReason(reason);
        String finalReason = normalizedReason == null ? "Canceled by customer" : normalizedReason;
        Instant canceledAt = Instant.now();
        send(new CancelTransferCommand(transferId, customer.customerId(), finalReason, canceledAt));
        return projectionAwaiter.awaitStatus(transferId, TransferStatus.CANCELED, PROJECTION_WAIT)
                .map(TransferResponse::from)
                .orElseGet(() -> expected(current, TransferStatus.CANCELED, canceledAt, finalReason));
    }

    public TransferResponse reject(String transferId, AuthenticatedCustomer operator, String reason) {
        TransferView current = queryService.requireAnyView(transferId);
        if (current.getStatus() == TransferStatus.REJECTED) {
            return TransferResponse.from(current);
        }
        requirePending(current, "reject");
        String normalizedReason = TransferRules.requireReason(reason);
        Instant rejectedAt = Instant.now();
        send(new RejectTransferCommand(
                transferId, operator.customerId(), normalizedReason, rejectedAt));
        return projectionAwaiter.awaitStatus(transferId, TransferStatus.REJECTED, PROJECTION_WAIT)
                .map(TransferResponse::from)
                .orElseGet(() -> expected(current, TransferStatus.REJECTED, rejectedAt, normalizedReason));
    }

    private TransferOperationResult replay(TransferIdempotencyRecord record, String requestHash) {
        if (!record.getRequestHash().equals(requestHash)) {
            throw BusinessRuleException.conflict("IDEMPOTENCY_KEY_REUSED",
                    "This Idempotency-Key was already used with a different request payload.");
        }
        Optional<TransferView> view = queryService.findAny(record.getTransferId());
        if (view.isPresent()) {
            return new TransferOperationResult(
                    new TransferCreateResponse(TransferResponse.from(view.get()), true), true);
        }
        // The command completed (or is completing) but the read model is not caught up.
        // Build an honest PENDING response from the idempotency record's stored metadata.
        TransferResponse pending = new TransferResponse(
                record.getTransferId(),
                record.getCustomerId(),
                null,
                record.getBeneficiaryFirstName(),
                record.getBeneficiaryLastName(),
                null,
                null,
                "MAD",
                null,
                null,
                TransferStatus.PENDING,
                record.getCreatedAt(),
                null, null, null, null,
                record.getCreatedAt());
        return new TransferOperationResult(new TransferCreateResponse(pending, false), true);
    }

    private TransferResponse fallback(String transferId, BeneficiarySnapshot beneficiary,
                                      String sourceRib, BigDecimal amount, String description,
                                      ma.enset.banking.transfer.domain.TransferType type,
                                      TransferStatus status, Instant at) {
        return new TransferResponse(
                transferId,
                beneficiary.customerId(),
                beneficiary.id(),
                beneficiary.firstName(),
                beneficiary.lastName(),
                sourceRib,
                amount,
                TransferRules.CURRENCY,
                description,
                type,
                status,
                at,
                null, null, null, null,
                at);
    }

    private TransferResponse expected(TransferView current, TransferStatus status, Instant at, String reason) {
        return new TransferResponse(
                current.getId(),
                current.getCustomerId(),
                current.getBeneficiaryId(),
                current.getBeneficiaryFirstName(),
                current.getBeneficiaryLastName(),
                current.getSourceAccountRib(),
                current.getAmount(),
                current.getCurrency(),
                current.getDescription(),
                current.getType(),
                status,
                current.getRequestedAt(),
                status == TransferStatus.EXECUTED ? at : current.getExecutedAt(),
                status == TransferStatus.REJECTED ? at : current.getRejectedAt(),
                status == TransferStatus.CANCELED ? at : current.getCanceledAt(),
                reason,
                at);
    }

    private void requirePending(TransferView current, String action) {
        if (current.getStatus() != TransferStatus.PENDING) {
            throw BusinessRuleException.conflict("TRANSFER_TERMINAL_STATE",
                    "Cannot " + action + " a transfer in status " + current.getStatus() + ".");
        }
    }

    private void send(Object command) {
        try {
            commandGateway.sendAndWait(command);
        } catch (RuntimeException ex) {
            BusinessRuleException business = findBusinessRule(ex);
            if (business != null) {
                throw business;
            }
            throw ex;
        }
    }

    private void release(String idempotencyRecordId) {
        if (idempotencyRecordId == null) {
            return;
        }
        try {
            idempotencyService.release(idempotencyRecordId);
        } catch (RuntimeException cleanupFailure) {
            log.warn("Could not release transfer idempotency reservation {}: {}",
                    idempotencyRecordId, cleanupFailure.getMessage());
        }
    }

    private static String requestHash(String customerId, CreateTransferRequest request, String sourceRib) {
        String canonical = String.join("|",
                customerId,
                request.beneficiaryId(),
                sourceRib,
                request.amount().setScale(2).toPlainString(),
                request.description().trim(),
                request.type() == null ? "" : request.type().name());
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available", ex);
        }
    }

    private static BusinessRuleException findBusinessRule(Throwable throwable) {
        Throwable current = throwable;
        for (int i = 0; current != null && i < 10; i++) {
            if (current instanceof BusinessRuleException business) {
                return business;
            }
            current = current.getCause();
        }
        return null;
    }
}
