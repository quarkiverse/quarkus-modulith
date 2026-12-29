package io.quarkiverse.modulith.events.jpa.deployment.tck;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.events.core.EventPublicationRepository;
import io.quarkiverse.modulith.events.core.EventSerializer;
import io.quarkiverse.modulith.events.jpa.JpaEventPublication;
import io.quarkiverse.modulith.events.tck.AbandonedPublicationsContract;
import io.quarkiverse.modulith.events.tck.TckEvent;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * The contract on a real PostgreSQL from Dev Services, where Hibernate ORM limits the status column with a check
 * constraint and a failed statement ends the transaction.
 */
public class JpaPostgresAbandonedContractTest extends AbandonedPublicationsContract {

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(Tables.class, Statements.class, TransactionalRepository.class))
            .withConfigurationResource("application-postgresql.properties")
            .overrideConfigKey("quarkus.modulith.events.completion-mode", "update");

    @Inject
    EventPublicationRepository jpa;

    @Inject
    EntityManager entityManager;

    @Inject
    EventSerializer serializer;

    @BeforeEach
    void clear() {
        Tables.clear(entityManager, List.of("JpaEventPublication"));
    }

    @Override
    protected EventPublicationRepository repository() {
        return new TransactionalRepository(jpa);
    }

    @Override
    protected Optional<UUID> insertWithoutStatus(String eventId) {
        JpaEventPublication row = new JpaEventPublication();
        row.id = UUID.randomUUID();
        row.listenerId = LISTENER.value();
        row.eventType = TckEvent.class.getName();
        row.serializedEvent = serializer.serialize(new TckEvent(eventId)).toString();
        row.publicationDate = T0;
        QuarkusTransaction.requiringNew().run(() -> entityManager.persist(row));
        return Optional.of(row.id);
    }
}
