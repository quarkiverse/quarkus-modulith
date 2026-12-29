package io.quarkiverse.modulith.it.eventsneo4j.repository;

import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.neo4j.driver.Driver;

import io.quarkiverse.modulith.events.config.EventsConfig.CompletionMode;
import io.quarkiverse.modulith.events.core.EventPublicationRepository;
import io.quarkiverse.modulith.events.neo4j.runtime.EventHash;
import io.quarkiverse.modulith.events.tck.AbandonedPublicationsContract;
import io.quarkiverse.modulith.events.tck.TckEvent;
import io.quarkiverse.modulith.events.tck.TckEventSerializer;

class Neo4jAbandonedContractTest extends AbandonedPublicationsContract {

    private final Driver driver = Neo4j.emptyServer();
    private final EventPublicationRepository repository = Neo4j.repository(driver, CompletionMode.UPDATE);

    @Override
    protected EventPublicationRepository repository() {
        return repository;
    }

    @Override
    protected Optional<UUID> insertWithoutStatus(String eventId) {
        UUID id = UUID.randomUUID();
        String serialized = new TckEventSerializer().serialize(new TckEvent(eventId)).toString();
        driver.executableQuery("CREATE (p:Neo4jEventPublication) SET p = $properties")
                .withParameters(Map.of("properties", Map.of("identifier", id.toString(), "eventSerialized", serialized,
                        "eventHash", EventHash.sha256(serialized), "eventType", TckEvent.class.getName(),
                        "listenerId", LISTENER.value(), "publicationDate", T0.atOffset(ZoneOffset.UTC))))
                .execute();
        return Optional.of(id);
    }
}
