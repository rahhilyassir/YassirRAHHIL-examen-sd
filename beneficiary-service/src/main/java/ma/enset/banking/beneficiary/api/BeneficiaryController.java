package ma.enset.banking.beneficiary.api;

import jakarta.validation.Valid;
import ma.enset.banking.beneficiary.api.dto.BeneficiaryCreateResponse;
import ma.enset.banking.beneficiary.api.dto.BeneficiaryResponse;
import ma.enset.banking.beneficiary.api.dto.CreateBeneficiaryRequest;
import ma.enset.banking.beneficiary.application.BeneficiaryApplicationService;
import ma.enset.banking.beneficiary.application.BeneficiaryQueryService;
import ma.enset.banking.beneficiary.domain.BeneficiaryStatus;
import ma.enset.banking.beneficiary.domain.PersonType;
import ma.enset.banking.common.security.AuthenticatedCustomer;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/beneficiaries")
public class BeneficiaryController {

    private final BeneficiaryApplicationService applicationService;
    private final BeneficiaryQueryService queryService;

    public BeneficiaryController(BeneficiaryApplicationService applicationService,
                                 BeneficiaryQueryService queryService) {
        this.applicationService = applicationService;
        this.queryService = queryService;
    }

    @PostMapping
    public ResponseEntity<BeneficiaryCreateResponse> create(
            @Valid @RequestBody CreateBeneficiaryRequest request,
            @AuthenticationPrincipal AuthenticatedCustomer customer) {
        BeneficiaryCreateResponse response = applicationService.create(request, customer);
        return ResponseEntity
                .created(URI.create("/api/beneficiaries/" + response.beneficiary().id()))
                .header("X-Projection-Available", Boolean.toString(response.projectionAvailable()))
                .body(response);
    }

    @GetMapping
    public List<BeneficiaryResponse> list(
            @AuthenticationPrincipal AuthenticatedCustomer customer,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) BeneficiaryStatus status,
            @RequestParam(required = false) PersonType personType) {
        return queryService.list(customer.customerId(), query, status, personType);
    }

    @GetMapping("/{beneficiaryId}")
    public BeneficiaryResponse get(@PathVariable String beneficiaryId,
                                   @AuthenticationPrincipal AuthenticatedCustomer customer) {
        return queryService.get(customer.customerId(), beneficiaryId);
    }

    @PostMapping("/{beneficiaryId}/deactivate")
    public BeneficiaryResponse deactivate(@PathVariable String beneficiaryId,
                                          @AuthenticationPrincipal AuthenticatedCustomer customer) {
        return applicationService.deactivate(beneficiaryId, customer);
    }
}
