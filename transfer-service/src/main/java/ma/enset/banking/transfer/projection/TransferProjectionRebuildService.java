package ma.enset.banking.transfer.projection;

import ma.enset.banking.transfer.domain.TransferCanceledEvent;
import ma.enset.banking.transfer.domain.TransferExecutedEvent;
import ma.enset.banking.transfer.domain.TransferRejectedEvent;
import ma.enset.banking.transfer.domain.TransferRequestedEvent;
import org.axonframework.common.stream.BlockingStream;
import org.axonframework.eventhandling.TrackedEventMessage;
import org.axonframework.eventsourcing.eventstore.EventStore;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.concurrent.TimeUnit;

/**
 * Explicit transfer projection rebuild from the global event stream, bounded by the
 * tail token captured at the start. The write lock prevents live handlers interleaving.
 */
@Service
public class TransferProjectionRebuildService {

    private final EventStore eventStore;
    private final TransferViewRepository repository;
    private final TransferProjection projection;
    private final TransferProjectionLock projectionLock;

    public TransferProjectionRebuildService(EventStore eventStore,
                                            TransferViewRepository repository,
                                            TransferProjection projection,
                                            TransferProjectionLock projectionLock) {
        this.eventStore = eventStore;
        this.repository = repository;
        this.projection = projection;
        this.projectionLock = projectionLock;
    }

    public ProjectionRebuildResult rebuild() {
        return projectionLock.write(() -> {
            repository.deleteAllInBatch();
            var endToken = eventStore.createTailToken();
            if (endToken == null) {
                return new ProjectionRebuildResult(0, Instant.now());
            }
            long replayed = 0;
            try (BlockingStream<TrackedEventMessage<?>> stream = eventStore.openStream(null)) {
                while (true) {
                    if (!stream.hasNextAvailable(100, TimeUnit.MILLISECONDS)) {
                        break;
                    }
                    TrackedEventMessage<?> message = stream.nextAvailable();
                    if (message == null) {
                        break;
                    }
                    Object payload = message.getPayload();
                    if (payload instanceof TransferRequestedEvent event) {
                        projection.applyRequested(event);
                        replayed++;
                    } else if (payload instanceof TransferExecutedEvent event) {
                        projection.applyExecuted(event);
                        replayed++;
                    } else if (payload instanceof TransferRejectedEvent event) {
                        projection.applyRejected(event);
                        replayed++;
                    } else if (payload instanceof TransferCanceledEvent event) {
                        projection.applyCanceled(event);
                        replayed++;
                    }
                    if (endToken.equals(message.trackingToken())) {
                        break;
                    }
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Transfer projection rebuild was interrupted", ex);
            }
            return new ProjectionRebuildResult(replayed, Instant.now());
        });
    }

    public record ProjectionRebuildResult(long eventsReplayed, Instant rebuiltAt) {
    }
}
