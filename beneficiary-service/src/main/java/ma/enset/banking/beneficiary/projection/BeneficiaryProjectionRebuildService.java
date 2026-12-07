package ma.enset.banking.beneficiary.projection;

import ma.enset.banking.beneficiary.domain.BeneficiaryCreatedEvent;
import ma.enset.banking.beneficiary.domain.BeneficiaryDeactivatedEvent;
import org.axonframework.common.stream.BlockingStream;
import org.axonframework.eventhandling.TrackedEventMessage;
import org.axonframework.eventhandling.TrackingToken;
import org.axonframework.eventsourcing.eventstore.EventStore;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Explicit projection rebuild: reads the event stream up to the current head token
 * before touching the read model, then replaces projections in one transaction. This
 * avoids data loss if the event stream is unavailable and makes repeated rebuilds safe.
 */
@Service
public class BeneficiaryProjectionRebuildService {

    private final EventStore eventStore;
    private final BeneficiaryViewRepository repository;
    private final BeneficiaryProjection projection;
    private final BeneficiaryProjectionLock projectionLock;
    private final TransactionTemplate transactionTemplate;

    public BeneficiaryProjectionRebuildService(EventStore eventStore,
                                               BeneficiaryViewRepository repository,
                                               BeneficiaryProjection projection,
                                               BeneficiaryProjectionLock projectionLock,
                                               PlatformTransactionManager transactionManager) {
        this.eventStore = eventStore;
        this.repository = repository;
        this.projection = projection;
        this.projectionLock = projectionLock;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    public ProjectionRebuildResult rebuild() {
        return projectionLock.write(() -> {
            TrackingToken head = eventStore.createHeadToken();
            if (head == null) {
                return new ProjectionRebuildResult(0, Instant.now());
            }
            List<TrackedEventMessage<?>> messages = readUntil(head);
            if (messages.isEmpty()) {
                return new ProjectionRebuildResult(0, Instant.now());
            }
            transactionTemplate.executeWithoutResult(status -> {
                repository.deleteAllInBatch();
                for (TrackedEventMessage<?> message : messages) {
                    apply(message.getPayload());
                }
            });
            return new ProjectionRebuildResult(messages.size(), Instant.now());
        });
    }

    private List<TrackedEventMessage<?>> readUntil(TrackingToken head) {
        List<TrackedEventMessage<?>> messages = new ArrayList<>();
        try (BlockingStream<TrackedEventMessage<?>> stream = eventStore.openStream(null)) {
            while (true) {
                if (!stream.hasNextAvailable(1, TimeUnit.SECONDS)) {
                    break;
                }
                TrackedEventMessage<?> message = stream.nextAvailable();
                if (message == null) {
                    break;
                }
                Object payload = message.getPayload();
                if (payload instanceof BeneficiaryCreatedEvent
                        || payload instanceof BeneficiaryDeactivatedEvent) {
                    messages.add(message);
                }
                if (head.equals(message.trackingToken())) {
                    break;
                }
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Projection rebuild was interrupted", ex);
        }
        return messages;
    }

    private void apply(Object payload) {
        if (payload instanceof BeneficiaryCreatedEvent created) {
            projection.applyCreated(created);
        } else if (payload instanceof BeneficiaryDeactivatedEvent deactivated) {
            projection.applyDeactivated(deactivated);
        }
    }

    public record ProjectionRebuildResult(long eventsReplayed, Instant rebuiltAt) {
    }
}
