package io.quarkiverse.modulith.events.jpa.deployment.tck;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.events.EventPublication.Status;
import io.quarkiverse.modulith.events.core.EventPublicationRepository;
import io.quarkiverse.modulith.events.core.PageCriteria;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * An application whose database user may only read the publication table, as an instance that only exports the
 * metrics: the queries about abandoned publications answer, so they did not write to find out whether the table
 * takes the status.
 */
public class JpaReadOnlyUserTest {

    static final Instant T0 = Instant.parse("2026-01-01T10:00:00Z");
    static final String URL = "jdbc:h2:mem:readonlyuser";
    static final String OWNER_URL = URL + ";DB_CLOSE_DELAY=-1";
    static final String ABANDONED_ROW = "INSERT INTO event_publication (id, listener_id, event_type, serialized_event,"
            + " publication_date, completion_date, status, completion_attempts) VALUES ('" + UUID.randomUUID()
            + "', 'billing.on-order', 'io.quarkiverse.modulith.events.tck.TckEvent', '{\"id\":\"gave-up\"}',"
            + " TIMESTAMP WITH TIME ZONE '2026-01-01 10:00:00+00', TIMESTAMP WITH TIME ZONE '2026-01-01 10:00:05+00',"
            + " 'ABANDONED', 1)";

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(Tables.class, Statements.class, TransactionalRepository.class))
            .setBeforeAllCustomizer(JpaReadOnlyUserTest::createTheTableAsItsOwner)
            .overrideConfigKey("quarkus.datasource.db-kind", "h2")
            .overrideConfigKey("quarkus.datasource.jdbc.url", URL)
            .overrideConfigKey("quarkus.datasource.username", "reader")
            .overrideConfigKey("quarkus.datasource.password", "reader")
            .overrideConfigKey("quarkus.hibernate-orm.schema-management.strategy", "none")
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false");

    @Inject
    EventPublicationRepository jpa;

    static void createTheTableAsItsOwner() {
        try (Connection owner = DriverManager.getConnection(OWNER_URL, "sa", "");
                Statement statement = owner.createStatement()) {
            statement.execute("DROP ALL OBJECTS");
            statement.execute(JpaUnknownStatusTest.CREATE_TABLE);
            statement.execute(ABANDONED_ROW);
            statement.execute("CREATE USER IF NOT EXISTS reader PASSWORD 'reader'");
            statement.execute("GRANT SELECT ON event_publication TO reader");
        } catch (SQLException e) {
            throw new IllegalStateException("Could not create the publication table", e);
        }
    }

    @Test
    void answersQueriesAboutAbandonedPublicationsWithoutWriting() {
        // act
        List<Integer> found = QuarkusTransaction.requiringNew().call(() -> List.of(
                jpa.countByStatus(Status.ABANDONED), jpa.findByStatus(Status.ABANDONED).size(),
                jpa.findAbandonedPublications().size(),
                jpa.findAbandonedPublications(PageCriteria.first(T0.plusSeconds(60), 10)).size()));

        // assert
        assertThat(found).containsExactly(1, 1, 1, 1);
    }

    @Test
    void aWriteStillFailsForThatUser() {
        // act & assert
        assertThatThrownBy(() -> QuarkusTransaction.requiringNew()
                .call(() -> jpa.markAbandoned(UUID.randomUUID(), T0, Optional.empty())))
                .hasStackTraceContaining("Not enough rights");
    }
}
