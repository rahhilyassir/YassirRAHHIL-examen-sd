package ma.enset.banking.transfer.api;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import ma.enset.banking.common.security.AuthenticatedCustomer;
import ma.enset.banking.transfer.account.DemoAccountQueryService;
import ma.enset.banking.transfer.api.dto.CreateTransferRequest;
import ma.enset.banking.transfer.api.dto.TransferActionRequest;
import ma.enset.banking.transfer.api.dto.TransferCreateResponse;
import ma.enset.banking.transfer.api.dto.TransferResponse;
import ma.enset.banking.transfer.application.TransferApplicationService;
import ma.enset.banking.transfer.application.TransferOperationResult;
import ma.enset.banking.transfer.application.TransferQueryService;
import ma.enset.banking.transfer.domain.TransferStatus;
import ma.enset.banking.transfer.domain.TransferType;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/transfers")
@Validated
public class TransferController {

    private final TransferApplicationService applicationService;
    private final TransferQueryService queryService;
    private final DemoAccountQueryService demoAccountQueryService;

    public TransferController(TransferApplicationService applicationService,
                              TransferQueryService queryService,
                              DemoAccountQueryService demoAccountQueryService) {
        this.applicationService = applicationService;
        this.queryService = queryService;
        this.demoAccountQueryService = demoAccountQueryService;
    }

    @PostMapping
    public ResponseEntity<TransferCreateResponse> create(
            @Valid @RequestBody CreateTransferRequest request,
            @AuthenticationPrincipal AuthenticatedCustomer customer,
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        TransferOperationResult result = applicationService.create(
                request, customer, authorization, idempotencyKey);
        TransferCreateResponse body = result.response();

        HttpStatus status;
        if (!body.projectionAvailable()) {
            status = HttpStatus.ACCEPTED;
        } else if (result.replayed()) {
            status = HttpStatus.OK;
        } else {
            status = HttpStatus.CREATED;
        }

        ResponseEntity.BodyBuilder builder = ResponseEntity.status(status)
                .header("X-Projection-Available", Boolean.toString(body.projectionAvailable()));
        if (result.replayed()) {
            builder.header("Idempotent-Replay", "true");
        }
        if (status == HttpStatus.CREATED) {
            builder.location(URI.create("/api/transfers/" + body.transfer().id()));
        }
        return builder.body(body);
    }

    @GetMapping
    public List<TransferResponse> list(
            @AuthenticationPrincipal AuthenticatedCustomer customer,
            @RequestParam(required = false) TransferStatus status,
            @RequestParam(required = false) TransferType type,
            @RequestParam(required = false) String beneficiaryId,
            @RequestParam(defaultValue = "50") @Min(1) @Max(100) int limit) {
        if (customer.hasRole("OPERATOR")) {
            return queryService.listAll(status, type, beneficiaryId, limit);
        }
        return queryService.list(customer.customerId(), status, type, beneficiaryId, limit);
    }

    @GetMapping("/source-accounts")
    public List<DemoAccountQueryService.DemoAccountResponse> sourceAccounts() {
        return demoAccountQueryService.list();
    }

    @GetMapping("/{transferId}")
    public TransferResponse get(@PathVariable String transferId,
                                @AuthenticationPrincipal AuthenticatedCustomer customer) {
        if (customer.hasRole("OPERATOR")) {
            return TransferResponse.from(queryService.requireAnyView(transferId));
        }
        return queryService.get(customer.customerId(), transferId);
    }

    @PostMapping("/{transferId}/execute")
    public TransferResponse execute(@PathVariable String transferId,
                                    @AuthenticationPrincipal AuthenticatedCustomer customer) {
        return applicationService.execute(transferId, customer);
    }

    @PostMapping("/{transferId}/cancel")
    public TransferResponse cancel(@PathVariable String transferId,
                                   @RequestBody(required = false) TransferActionRequest action,
                                   @AuthenticationPrincipal AuthenticatedCustomer customer) {
        return applicationService.cancel(transferId, customer, action == null ? null : action.reason());
    }

    @PostMapping("/{transferId}/reject")
    public TransferResponse reject(@PathVariable String transferId,
                                   @RequestBody @Valid TransferActionRequest action,
                                   @AuthenticationPrincipal AuthenticatedCustomer operator) {
        return applicationService.reject(transferId, operator, action.reason());
    }
}
