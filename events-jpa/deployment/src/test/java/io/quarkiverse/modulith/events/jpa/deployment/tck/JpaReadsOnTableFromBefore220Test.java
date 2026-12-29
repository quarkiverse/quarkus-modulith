package io.quarkiverse.modulith.events.jpa.deployment.tck;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.List;

import javax.sql.DataSource;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.events.EventPublication.Status;
import io.quarkiverse.modulith.events.core.EventPublicationRepository;
import io.quarkiverse.modulith.events.core.PageCriteria;
import io.quarkiverse.modulith.events.core.PublicationTargetIdentifier;
import io.quarkiverse.modulith.events.core.TargetEventPublication;
import io.quarkiverse.modulith.events.tck.Publications;
import io.quarkiverse.modulith.events.tck.TckEvent;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * An application that only reads abandoned publications from a table created before 2.2.0, as the metrics gauge does
 * on its first scrape: the store finds out that the table has none without writing to it, and without failing the
 * transaction that asks.
 */
public class JpaReadsOnTableFromBefore220Test {

    static final Instant T0 = Instant.parse("2026-01-01T10:00:00Z");
    static final PublicationTargetIdentifier LISTENER = PublicationTargetIdentifier.of("billing.on-order");

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(Tables.class, Statements.class, TransactionalRepository.class))
            .overrideConfigKey("quarkus.datasource.db-kind", "h2")
            .overrideConfigKey("quarkus.datasource.jdbc.url",
                    "jdbc:h2:mem:readsbefore220;DB_CLOSE_DELAY=-1;INIT=" + JpaTableFromBefore220Test.CREATE_TABLE)
            .overrideConfigKey("quarkus.hibernate-orm.schema-management.strategy", "none")
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false");

    @Inject
    EventPublicationRepository jpa;

    @Inject
    DataSource dataSource;

    @Test
    void findsNoAbandonedPublicationWithoutWritingAndKeepsTheTransactionOfTheReader() throws SQLException {
        // act
        List<Integer> counts = QuarkusTransaction.requiringNew().call(() -> {
            jpa.create(TargetEventPublication.of(new TckEvent("kept"), LISTENER, T0));
            return List.of(jpa.countByStatus(Status.ABANDONED), jpa.findByStatus(Status.ABANDONED).size(),
                    jpa.findAbandonedPublications().size(),
                    jpa.findAbandonedPublications(PageCriteria.first(T0.plusSeconds(60), 10))
                            .size(),
                    jpa.deleteAbandonedPublicationsBefore(T0.plusSeconds(3600)));
        });

        // assert
        assertThat(counts).containsExactly(0, 0, 0, 0, 0);
        assertThat(Publications.events(QuarkusTransaction.requiringNew().call(jpa::findIncompletePublications)))
                .containsExactly("kept");
        assertThat(rows()).as("the reads inserted nothing to find out").isEqualTo(1);
    }

    private int rows() throws SQLException {
        try (Connection connection = dataSource.getConnection();
                Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("SELECT COUNT(*) FROM event_publication")) {
            result.next();
            return result.getInt(1);
        }
    }
}
