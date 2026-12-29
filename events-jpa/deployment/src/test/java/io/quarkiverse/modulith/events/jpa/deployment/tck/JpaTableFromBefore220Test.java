package io.quarkiverse.modulith.events.jpa.deployment.tck;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import javax.sql.DataSource;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.events.EventPublication.Status;
import io.quarkiverse.modulith.events.core.EventPublicationRepository;
import io.quarkiverse.modulith.events.core.PageCriteria;
import io.quarkiverse.modulith.events.core.PublicationTargetIdentifier;
import io.quarkiverse.modulith.events.core.TargetEventPublication;
import io.quarkiverse.modulith.events.tck.Publications;
import io.quarkiverse.modulith.events.tck.TckEvent;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * A table whose status column only takes the five statuses of the versions before 2.2.0, the way Hibernate ORM
 * created it on H2 (a native enum, which rejects even a comparison with another value). Hibernate ORM never alters
 * it: the store keeps working, records no abandoned publication and names none in any statement that would fail.
 */
public class JpaTableFromBefore220Test {

    static final Instant T0 = Instant.parse("2026-01-01T10:00:00Z");
    static final PublicationTargetIdentifier LISTENER = PublicationTargetIdentifier.of("billing.on-order");
    static final String CREATE_TABLE = "CREATE TABLE IF NOT EXISTS event_publication (id UUID NOT NULL PRIMARY KEY,"
            + " listener_id VARCHAR(512) NOT NULL, event_type VARCHAR(512) NOT NULL,"
            + " serialized_event CHARACTER LARGE OBJECT NOT NULL, publication_date TIMESTAMP(6) WITH TIME ZONE NOT NULL,"
            + " completion_date TIMESTAMP(6) WITH TIME ZONE,"
            + " status ENUM ('COMPLETED', 'FAILED', 'PROCESSING', 'PUBLISHED', 'RESUBMITTED'),"
            + " completion_attempts INTEGER, last_resubmission_date TIMESTAMP(6) WITH TIME ZONE)";

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(Tables.class, Statements.class, TransactionalRepository.class))
            .overrideConfigKey("quarkus.datasource.db-kind", "h2")
            .overrideConfigKey("quarkus.datasource.jdbc.url",
                    "jdbc:h2:mem:before220;DB_CLOSE_DELAY=-1;INIT=" + CREATE_TABLE)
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
    void recordsNoAbandonedPublicationAndLeavesItToBeMarkedFailed() {
        // arrange
        EventPublicationRepository repository = new TransactionalRepository(jpa);
        TargetEventPublication publication = repository.create(TargetEventPublication.of(new TckEvent("e-1"), LISTENER,
                T0));
        repository.markProcessing(publication.getIdentifier());

        // act
        boolean abandoned = repository.markAbandoned(publication.getIdentifier(), T0.plusSeconds(5),
                Optional.of(Status.PROCESSING));
        boolean again = repository.markAbandoned(publication.getIdentifier(), T0.plusSeconds(5), Optional.empty());
        repository.markFailed(publication.getIdentifier());

        // assert
        assertThat(abandoned).isFalse();
        assertThat(again).isFalse();
        assertThat(Publications.single(repository.findIncompletePublications())).satisfies(p -> {
            assertThat(p.getStatus()).isEqualTo(Status.FAILED);
            assertThat(p.getCompletionAttempts()).isEqualTo(1);
            assertThat(p.getCompletionDate()).isEmpty();
        });
        assertThat(repository.findAbandonedPublications()).isEmpty();
        assertThat(repository.findAbandonedPublications(PageCriteria.first(T0.plusSeconds(60), 10))).isEmpty();
        assertThat(repository.findByStatus(Status.ABANDONED)).isEmpty();
        assertThat(repository.countByStatus(Status.ABANDONED)).isZero();
        assertThat(repository.deleteAbandonedPublicationsBefore(T0.plusSeconds(3600))).isZero();
    }

    @Test
    void deliversResubmitsCompletesAndCleansUpAsBefore() {
        // arrange
        EventPublicationRepository repository = new TransactionalRepository(jpa);
        TargetEventPublication done = repository.create(TargetEventPublication.of(new TckEvent("done"), LISTENER, T0));
        TargetEventPublication failed = repository.create(TargetEventPublication.of(new TckEvent("failed"), LISTENER,
                T0.plusSeconds(1)));
        repository.markAbandoned(failed.getIdentifier(), T0.plusSeconds(2), Optional.empty());

        // act
        repository.markProcessing(done.getIdentifier());
        repository.markCompleted(done.getIdentifier(), T0.plusSeconds(5));
        repository.markFailed(failed.getIdentifier());
        boolean claimed = repository.claim(failed.getIdentifier(), Set.of(Status.FAILED), T0, T0.plusSeconds(10));
        List<TargetEventPublication> completed = repository.findCompletedPublications();
        List<TargetEventPublication> completedPage = repository.findCompletedPublications(
                PageCriteria.first(T0.plusSeconds(60), 10));
        int completedCount = repository.countByStatus(Status.COMPLETED);
        int deleted = repository.deleteCompletedPublicationsCompletedBefore(T0.plusSeconds(60));
        repository.deleteCompletedPublications();

        // assert
        assertThat(claimed).isTrue();
        assertThat(Publications.events(completed)).containsExactly("done");
        assertThat(Publications.events(completedPage)).containsExactly("done");
        assertThat(completedCount).isEqualTo(1);
        assertThat(deleted).isEqualTo(1);
        assertThat(Publications.single(repository.findIncompletePublications()).getStatus())
                .isEqualTo(Status.RESUBMITTED);
    }

    @Test
    void theColumnAcceptsTheStatusOnceItIsWidenedAsDocumented() throws SQLException {
        // arrange
        execute("CREATE TABLE widened (status ENUM ('COMPLETED', 'FAILED', 'PROCESSING', 'PUBLISHED', 'RESUBMITTED'))");
        execute("INSERT INTO widened VALUES ('FAILED')");

        // act
        execute("ALTER TABLE widened ALTER COLUMN status SET DATA TYPE"
                + " ENUM ('ABANDONED', 'COMPLETED', 'FAILED', 'PROCESSING', 'PUBLISHED', 'RESUBMITTED')");
        int updated = execute("UPDATE widened SET status = 'ABANDONED' WHERE status = 'FAILED'");

        // assert
        assertThat(updated).isEqualTo(1);
    }

    private int execute(String sql) throws SQLException {
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            return statement.executeUpdate(sql);
        }
    }
}
