package io.quarkiverse.modulith.it.eventsjdbc.repository;

import java.util.Arrays;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.AfterParameterizedClassInvocation;
import org.junit.jupiter.params.BeforeParameterizedClassInvocation;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.MethodSource;

import io.quarkiverse.modulith.events.config.EventsConfig.CompletionMode;
import io.quarkiverse.modulith.events.core.EventPublicationRepository;
import io.quarkiverse.modulith.events.jdbc.runtime.DatabaseSchemaInitializer;
import io.quarkiverse.modulith.events.jdbc.runtime.JdbcOperations;
import io.quarkiverse.modulith.events.tck.AbandonedPublicationsContract;
import io.quarkiverse.modulith.events.tck.TckEvent;
import io.quarkiverse.modulith.events.tck.TckEventSerializer;

/**
 * The version 2 structure only: the legacy structure has no status column, so nothing is marked abandoned there.
 */
@ParameterizedClass(name = "{0}")
@MethodSource("targets")
class JdbcAbandonedContractTest extends AbandonedPublicationsContract {

    private final RepositoryTarget target;
    private final EventPublicationRepository repository;

    JdbcAbandonedContractTest(RepositoryTarget target) {
        this.target = target;
        this.repository = JdbcRepositoryContractTest.repository(target);
    }

    static Stream<RepositoryTarget> targets() {
        return TestDatabase.selected(Arrays.stream(TestDatabase.values()))
                .map(database -> new RepositoryTarget(database, false, CompletionMode.UPDATE));
    }

    @BeforeParameterizedClassInvocation
    static void createTables(RepositoryTarget target) {
        Tables.drop(Databases.dataSource(target.database()), Optional.empty());
        new DatabaseSchemaInitializer(JdbcRepositoryContractTest.store(target)).initialize();
    }

    @AfterParameterizedClassInvocation
    static void dropTables(RepositoryTarget target) {
        Tables.drop(Databases.dataSource(target.database()), Optional.empty());
    }

    @BeforeEach
    void clearTables() {
        Tables.clear(Databases.dataSource(target.database()), Optional.empty());
    }

    @Override
    protected EventPublicationRepository repository() {
        return repository;
    }

    @Override
    protected Optional<UUID> insertWithoutStatus(String eventId) {
        UUID id = UUID.randomUUID();
        new JdbcOperations(Databases.dataSource(target.database())).update("INSERT INTO EVENT_PUBLICATION (ID, "
                + "EVENT_TYPE, LISTENER_ID, PUBLICATION_DATE, SERIALIZED_EVENT) VALUES ('" + id + "', ?, ?, ?, ?)",
                TckEvent.class.getName(), LISTENER.value(), T0, new TckEventSerializer().serialize(new TckEvent(eventId)));
        return Optional.of(id);
    }
}
