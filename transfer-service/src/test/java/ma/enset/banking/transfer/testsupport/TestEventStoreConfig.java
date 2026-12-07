package ma.enset.banking.transfer.testsupport;

import org.axonframework.eventsourcing.eventstore.EmbeddedEventStore;
import org.axonframework.eventsourcing.eventstore.EventStore;
import org.axonframework.eventsourcing.eventstore.inmemory.InMemoryEventStorageEngine;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Tests use a genuine EmbeddedEventStore with in-memory persistence. Axon Server
 * integration is verified by the Docker Compose smoke test.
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
