package ma.enset.banking.transfer.projection;

import ma.enset.banking.transfer.domain.TransferCanceledEvent;
import ma.enset.banking.transfer.domain.TransferExecutedEvent;
import ma.enset.banking.transfer.domain.TransferRejectedEvent;
import ma.enset.banking.transfer.domain.TransferRequestedEvent;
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
 * Explicit transfer projection rebuild. Reads to the current head first, then replaces
 * the read model atomically, so a failed event-store read cannot erase projections.
 */
@Service
public class TransferProjectionRebuildService {

    private final EventStore eventStore;
    private final TransferViewRepository repository;
    private final TransferProjection projection;
    private final TransferProjectionLock projectionLock;
    private final TransactionTemplate transactionTemplate;

    public TransferProjectionRebuildService(EventStore eventStore,
                                            TransferViewRepository repository,
                                            TransferProjection projection,
                                            TransferProjectionLock projectionLock,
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
                if (payload instanceof TransferRequestedEvent
                        || payload instanceof TransferExecutedEvent
                        || payload instanceof TransferRejectedEvent
                        || payload instanceof TransferCanceledEvent) {
                    messages.add(message);
                }
                if (head.equals(message.trackingToken())) {
                    break;
                }
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Transfer projection rebuild was interrupted", ex);
        }
        return messages;
    }

    private void apply(Object payload) {
        if (payload instanceof TransferRequestedEvent event) {
            projection.applyRequested(event);
        } else if (payload instanceof TransferExecutedEvent event) {
            projection.applyExecuted(event);
        } else if (payload instanceof TransferRejectedEvent event) {
            projection.applyRejected(event);
        } else if (payload instanceof TransferCanceledEvent event) {
            projection.applyCanceled(event);
        }
    }

    public record ProjectionRebuildResult(long eventsReplayed, Instant rebuiltAt) {
    }
}
