package ma.enset.banking.beneficiary.projection;

import ma.enset.banking.beneficiary.domain.BeneficiaryCreatedEvent;
import ma.enset.banking.beneficiary.domain.BeneficiaryDeactivatedEvent;
import org.axonframework.common.stream.BlockingStream;
import org.axonframework.eventhandling.TrackedEventMessage;
import org.axonframework.eventsourcing.eventstore.EventStore;
import org.springframework.stereotype.Service;

import java.time.Instant;

/**
 * Explicit projection rebuild: clears the read model and replays the global event stream.
 * This is a maintenance operation; the write lock prevents live handlers from
 * interleaving. Safe to repeat because handlers are idempotent.
 */
@Service
public class BeneficiaryProjectionRebuildService {

    private final EventStore eventStore;
    private final BeneficiaryViewRepository repository;
    private final BeneficiaryProjection projection;
    private final BeneficiaryProjectionLock projectionLock;

    public BeneficiaryProjectionRebuildService(EventStore eventStore,
                                               BeneficiaryViewRepository repository,
                                               BeneficiaryProjection projection,
                                               BeneficiaryProjectionLock projectionLock) {
        this.eventStore = eventStore;
        this.repository = repository;
        this.projection = projection;
        this.projectionLock = projectionLock;
    }

    public ProjectionRebuildResult rebuild() {
        return projectionLock.write(() -> {
            repository.deleteAllInBatch();
            var endToken = eventStore.createTailToken();
            long replayed = 0;
            if (endToken == null) {
                return new ProjectionRebuildResult(0, Instant.now());
            }
            try (BlockingStream<TrackedEventMessage<?>> stream = eventStore.openStream(null)) {
                while (true) {
                    boolean available;
                    try {
                        available = stream.hasNextAvailable(100, java.util.concurrent.TimeUnit.MILLISECONDS);
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                        throw new IllegalStateException("Projection rebuild was interrupted", ex);
                    }
                    if (!available) {
                        break;
                    }
                    TrackedEventMessage<?> message = stream.nextAvailable();
                    if (message == null) {
                        break;
                    }
                    Object payload = message.getPayload();
                    if (payload instanceof BeneficiaryCreatedEvent created) {
                        projection.applyCreated(created);
                        replayed++;
                    } else if (payload instanceof BeneficiaryDeactivatedEvent deactivated) {
                        projection.applyDeactivated(deactivated);
                        replayed++;
                    }
                    if (endToken.equals(message.trackingToken())) {
                        break;
                    }
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Projection rebuild was interrupted", ex);
            }
            return new ProjectionRebuildResult(replayed, Instant.now());
        });
    }

    public record ProjectionRebuildResult(long eventsReplayed, Instant rebuiltAt) {
    }
}
