package ma.enset.banking.beneficiary.testsupport;

import org.axonframework.eventsourcing.eventstore.EmbeddedEventStore;
import org.axonframework.eventsourcing.eventstore.EventStore;
import org.axonframework.eventsourcing.eventstore.inmemory.InMemoryEventStorageEngine;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Tests must not depend on Axon Server. The real event store is exercised by the
 * Docker Compose smoke test; unit/integration tests use a genuine EmbeddedEventStore
 * with an in-memory storage engine (still real Axon event-sourcing semantics).
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestEventStoreConfig {

    @Bean
    @Primary
    public EventStore eventStore() {
        return EmbeddedEventStore.builder()
                .storageEngine(new InMemoryEventStorageEngine())
                .build();
    }
}
