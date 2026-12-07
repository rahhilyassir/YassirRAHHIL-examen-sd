package ma.enset.banking.transfer.projection;

import ma.enset.banking.transfer.domain.TransferCanceledEvent;
import ma.enset.banking.transfer.domain.TransferExecutedEvent;
import ma.enset.banking.transfer.domain.TransferRejectedEvent;
import ma.enset.banking.transfer.domain.TransferRequestedEvent;
import ma.enset.banking.transfer.domain.TransferStatus;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Idempotent transfer projection. A duplicate creation is ignored; terminal events only
 * apply while the row is still PENDING, so replay/duplicate delivery cannot move a
 * terminal transfer back or emit duplicate terminal state.
 */
@Component
@ProcessingGroup(TransferProjection.PROCESSOR_NAME)
public class TransferProjection {

    public static final String PROCESSOR_NAME = "transfer-projection";

    private final TransferViewRepository repository;
    private final TransferProjectionLock projectionLock;

    public TransferProjection(TransferViewRepository repository, TransferProjectionLock projectionLock) {
        this.repository = repository;
        this.projectionLock = projectionLock;
    }

    @EventHandler
    @Transactional
    public void on(TransferRequestedEvent event) {
        projectionLock.read(() -> applyRequested(event));
    }

    @EventHandler
    @Transactional
    public void on(TransferExecutedEvent event) {
        projectionLock.read(() -> applyExecuted(event));
    }

    @EventHandler
    @Transactional
    public void on(TransferRejectedEvent event) {
        projectionLock.read(() -> applyRejected(event));
    }

    @EventHandler
    @Transactional
    public void on(TransferCanceledEvent event) {
        projectionLock.read(() -> applyCanceled(event));
    }

    public void applyRequested(TransferRequestedEvent event) {
        if (repository.existsById(event.transferId())) {
            return;
        }
        repository.save(TransferView.from(event));
    }

    public void applyExecuted(TransferExecutedEvent event) {
        repository.findById(event.transferId()).ifPresent(view -> {
            if (view.getStatus() == TransferStatus.PENDING) {
                view.execute(event.executedAt());
                repository.save(view);
            }
        });
    }

    public void applyRejected(TransferRejectedEvent event) {
        repository.findById(event.transferId()).ifPresent(view -> {
            if (view.getStatus() == TransferStatus.PENDING) {
                view.reject(event.reason(), event.rejectedAt());
                repository.save(view);
            }
        });
    }

    public void applyCanceled(TransferCanceledEvent event) {
        repository.findById(event.transferId()).ifPresent(view -> {
            if (view.getStatus() == TransferStatus.PENDING) {
                view.cancel(event.reason(), event.canceledAt());
                repository.save(view);
            }
        });
    }
}
