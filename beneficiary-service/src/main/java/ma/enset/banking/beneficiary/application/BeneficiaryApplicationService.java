package ma.enset.banking.beneficiary.application;

import ma.enset.banking.beneficiary.api.dto.BeneficiaryCreateResponse;
import ma.enset.banking.beneficiary.api.dto.BeneficiaryResponse;
import ma.enset.banking.beneficiary.api.dto.CreateBeneficiaryRequest;
import ma.enset.banking.beneficiary.domain.BeneficiaryStatus;
import ma.enset.banking.beneficiary.domain.CreateBeneficiaryCommand;
import ma.enset.banking.beneficiary.domain.DeactivateBeneficiaryCommand;
import ma.enset.banking.beneficiary.projection.BeneficiaryView;
import ma.enset.banking.beneficiary.validation.RibValidationPort;
import ma.enset.banking.beneficiary.validation.RibValidationResult;
import ma.enset.banking.common.error.BusinessRuleException;
import ma.enset.banking.common.security.AuthenticatedCustomer;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

@Service
public class BeneficiaryApplicationService {

    private static final Logger log = LoggerFactory.getLogger(BeneficiaryApplicationService.class);
    private static final Duration PROJECTION_WAIT = Duration.ofSeconds(3);

    private final RibValidationPort ribValidationPort;
    private final BeneficiaryCreationRegistry creationRegistry;
    private final BeneficiaryQueryService queryService;
    private final BeneficiaryProjectionAwaiter projectionAwaiter;
    private final CommandGateway commandGateway;

    public BeneficiaryApplicationService(RibValidationPort ribValidationPort,
                                         BeneficiaryCreationRegistry creationRegistry,
                                         BeneficiaryQueryService queryService,
                                         BeneficiaryProjectionAwaiter projectionAwaiter,
                                         CommandGateway commandGateway) {
        this.ribValidationPort = ribValidationPort;
        this.creationRegistry = creationRegistry;
        this.queryService = queryService;
        this.projectionAwaiter = projectionAwaiter;
        this.commandGateway = commandGateway;
    }

    public BeneficiaryCreateResponse create(CreateBeneficiaryRequest request, AuthenticatedCustomer customer) {
        RibValidationResult validation = ribValidationPort.validate(request.rib());
        if (!validation.valid()) {
            throw BusinessRuleException.validation(validation.code(), validation.message());
        }
        String rib = validation.normalizedRib();
        String customerId = customer.customerId();
        String beneficiaryId = BeneficiaryIds.forCustomerAndRib(customerId, rib);

        queryService.viewByCustomerAndRib(customerId, rib).ifPresent(existing -> {
            throw BusinessRuleException.conflict("BENEFICIARY_ALREADY_EXISTS",
                    "A beneficiary with this RIB already exists (id " + existing.getId() + ").");
        });

        try {
            creationRegistry.reserve(beneficiaryId, customerId, rib);
        } catch (DataIntegrityViolationException ex) {
            throw BusinessRuleException.conflict("BENEFICIARY_ALREADY_EXISTS",
                    "A beneficiary with this RIB already exists or is being created.");
        }

        Instant createdAt = Instant.now();
        String firstName = request.firstName().trim();
        String lastName = request.lastName().trim();
        try {
            commandGateway.sendAndWait(new CreateBeneficiaryCommand(
                    beneficiaryId, customerId, firstName, lastName, rib, request.personType(), createdAt));
        } catch (RuntimeException ex) {
            releaseReservation(beneficiaryId);
            BusinessRuleException business = findBusinessRule(ex);
            if (business != null) {
                throw business;
            }
            if (queryService.view(customerId, beneficiaryId).isPresent()) {
                throw BusinessRuleException.conflict("BENEFICIARY_ALREADY_EXISTS",
                        "A beneficiary with this RIB already exists (id " + beneficiaryId + ").");
            }
            throw ex;
        }

        Optional<BeneficiaryView> view = projectionAwaiter.await(beneficiaryId, PROJECTION_WAIT);
        if (view.isPresent()) {
            return new BeneficiaryCreateResponse(BeneficiaryResponse.from(view.get()), true);
        }
        BeneficiaryResponse fallback = new BeneficiaryResponse(
                beneficiaryId, customerId, firstName, lastName, rib, request.personType(),
                BeneficiaryStatus.ACTIVE, createdAt, createdAt);
        return new BeneficiaryCreateResponse(fallback, false);
    }

    public BeneficiaryResponse deactivate(String beneficiaryId, AuthenticatedCustomer customer) {
        String customerId = customer.customerId();
        BeneficiaryView current = queryService.requireView(customerId, beneficiaryId);
        if (current.getStatus() == BeneficiaryStatus.INACTIVE) {
            return BeneficiaryResponse.from(current);
        }

        Instant deactivatedAt = Instant.now();
        try {
            commandGateway.sendAndWait(new DeactivateBeneficiaryCommand(beneficiaryId, customerId, deactivatedAt));
        } catch (RuntimeException ex) {
            BusinessRuleException business = findBusinessRule(ex);
            if (business != null) {
                // A concurrent request may already have deactivated it; reflect the
                // authoritative projection when that race happened.
                Optional<BeneficiaryView> latest = queryService.view(customerId, beneficiaryId);
                if (latest.isPresent() && latest.get().getStatus() == BeneficiaryStatus.INACTIVE
                        && "BENEFICIARY_ALREADY_INACTIVE".equals(business.getCode())) {
                    return BeneficiaryResponse.from(latest.get());
                }
                throw business;
            }
            throw ex;
        }

        return projectionAwaiter.awaitStatus(beneficiaryId, BeneficiaryStatus.INACTIVE, PROJECTION_WAIT)
                .map(BeneficiaryResponse::from)
                .orElseGet(() -> new BeneficiaryResponse(
                        current.getId(), current.getCustomerId(), current.getFirstName(), current.getLastName(),
                        current.getRib(), current.getPersonType(), BeneficiaryStatus.INACTIVE,
                        current.getCreatedAt(), deactivatedAt));
    }

    private void releaseReservation(String beneficiaryId) {
        try {
            creationRegistry.release(beneficiaryId);
        } catch (RuntimeException cleanupFailure) {
            log.warn("Could not release beneficiary creation reservation {}: {}",
                    beneficiaryId, cleanupFailure.getMessage());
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
