package io.quarkiverse.modulith.events.jpa.deployment.tck;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import javax.sql.DataSource;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.events.core.EventPublicationRepository;
import io.quarkiverse.modulith.events.core.PublicationTargetIdentifier;
import io.quarkiverse.modulith.events.core.TargetEventPublication;
import io.quarkiverse.modulith.events.tck.Publications;
import io.quarkiverse.modulith.events.tck.TckEvent;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * A table whose status column is plain text, as Spring Modulith's or a migration tool's, holding a status a newer
 * version wrote. The read fails, saying so.
 */
public class JpaUnknownStatusTest {

    static final Instant T0 = Instant.parse("2026-01-01T10:00:00Z");
    static final String CREATE_TABLE = "CREATE TABLE IF NOT EXISTS event_publication (id UUID NOT NULL PRIMARY KEY,"
            + " listener_id VARCHAR(512) NOT NULL, event_type VARCHAR(512) NOT NULL,"
            + " serialized_event CHARACTER LARGE OBJECT NOT NULL, publication_date TIMESTAMP(6) WITH TIME ZONE NOT NULL,"
            + " completion_date TIMESTAMP(6) WITH TIME ZONE, status VARCHAR(32),"
            + " completion_attempts INTEGER, last_resubmission_date TIMESTAMP(6) WITH TIME ZONE)";

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(Tables.class, Statements.class, TransactionalRepository.class))
            .overrideConfigKey("quarkus.datasource.db-kind", "h2")
            .overrideConfigKey("quarkus.datasource.jdbc.url",
                    "jdbc:h2:mem:unknownstatus;DB_CLOSE_DELAY=-1;INIT=" + CREATE_TABLE)
            .overrideConfigKey("quarkus.hibernate-orm.schema-management.strategy", "none")
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false");

    @Inject
    EventPublicationRepository jpa;

    @Inject
    DataSource dataSource;

    @BeforeEach
    void clear() throws SQLException {
        execute("DELETE FROM event_publication");
    }

    @Test
    void failsTheReadOfAStatusOfANewerVersionSayingSo() throws SQLException {
        // arrange
        EventPublicationRepository repository = new TransactionalRepository(jpa);
        execute("INSERT INTO event_publication (id, listener_id, event_type, serialized_event, publication_date, status)"
                + " VALUES ('" + UUID.randomUUID() + "', 'billing.on-order', '" + TckEvent.class.getName()
                + "', '{\"id\":\"future\"}', TIMESTAMP WITH TIME ZONE '2026-01-01 10:00:00+00', 'SUPERSEDED')");

        // act & assert
        assertThatThrownBy(repository::findIncompletePublications).isInstanceOf(IllegalStateException.class)
                .hasMessage("An event publication has a status this version does not know: a newer version of Quarkus"
                        + " Modulith or Spring Modulith shares the event publication tables. Run this application with"
                        + " that version, or give the publication a status this version knows");
    }

    @Test
    void readsAndAbandonsOnATableWithATextStatus() {
        // arrange
        EventPublicationRepository repository = new TransactionalRepository(jpa);
        TargetEventPublication publication = repository.create(TargetEventPublication.of(new TckEvent("e-1"),
                PublicationTargetIdentifier.of("billing.on-order"), T0));

        // act
        boolean abandoned = repository.markAbandoned(publication.getIdentifier(), T0.plusSeconds(5),
                Optional.empty());

        // assert
        assertThat(abandoned).isTrue();
        assertThat(Publications.events(repository.findAbandonedPublications())).containsExactly("e-1");
    }

    private void execute(String sql) throws SQLException {
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.executeUpdate(sql);
        }
    }
}
