package ma.enset.banking.beneficiary.projection;

import ma.enset.banking.beneficiary.domain.BeneficiaryCreatedEvent;
import ma.enset.banking.beneficiary.domain.BeneficiaryDeactivatedEvent;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Idempotent projection handlers. Redelivery of a creation event never resets a later
 * deactivation, and a duplicate deactivation is a no-op.
 */
@Component
@ProcessingGroup(BeneficiaryProjection.PROCESSOR_NAME)
public class BeneficiaryProjection {

    public static final String PROCESSOR_NAME = "beneficiary-projection";

    private final BeneficiaryViewRepository repository;
    private final BeneficiaryProjectionLock projectionLock;

    public BeneficiaryProjection(BeneficiaryViewRepository repository, BeneficiaryProjectionLock projectionLock) {
        this.repository = repository;
        this.projectionLock = projectionLock;
    }

    @EventHandler
    @Transactional
    public void on(BeneficiaryCreatedEvent event) {
        projectionLock.read(() -> applyCreated(event));
    }

    @EventHandler
    @Transactional
    public void on(BeneficiaryDeactivatedEvent event) {
        projectionLock.read(() -> applyDeactivated(event));
    }

    /**
     * Shared by the event handler and the explicit replay/rebuild path.
     */
    public void applyCreated(BeneficiaryCreatedEvent event) {
        if (repository.existsById(event.beneficiaryId())) {
            return;
        }
        repository.save(BeneficiaryView.from(event));
    }

    public void applyDeactivated(BeneficiaryDeactivatedEvent event) {
        repository.findById(event.beneficiaryId()).ifPresent(view -> {
            if (view.getStatus() == ma.enset.banking.beneficiary.domain.BeneficiaryStatus.ACTIVE) {
                view.deactivate(event.deactivatedAt());
                repository.save(view);
            }
        });
    }
}
