package io.quarkiverse.modulith.flyway.deployment;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.resource.LoadableResource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.flyway.deployment.fixtures.nested.shipping.Shipments;
import io.quarkiverse.modulith.flyway.deployment.fixtures.nested.shipping.tracking.Tracker;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * A database that 2.1 migrated: the file in {@code shipping/tracking} ran as a migration of {@code shipping}. The
 * folder now belongs to the nested module {@code shipping.tracking}, which must not run the file again.
 */
public class MovedNestedMigrationsTest {

    static final String URL = "jdbc:h2:mem:moved-nested-migrations;DB_CLOSE_DELAY=-1";
    static final String USER = "sa";
    static final String ROOT = "db/migration/__root/V1__log.sql";
    static final String SHIPPING = "db/migration/shipping/V1__shipping.sql";
    static final String TRACKING = "db/migration/shipping/tracking/V2__tracking.sql";

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addPackage(Shipments.class.getPackage())
                    .addPackage(Tracker.class.getPackage())
                    .addAsResource("flyway/root.sql", ROOT)
                    .addAsResource("flyway/shipping.sql", SHIPPING)
                    .addAsResource("flyway/tracking.sql", TRACKING))
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false")
            .overrideConfigKey("quarkus.modulith.base-package", "io.quarkiverse.modulith.flyway.deployment.fixtures.nested")
            .overrideConfigKey("quarkus.modulith.flyway.enabled", "true")
            .overrideConfigKey("quarkus.flyway.migrate-at-start", "true")
            .overrideConfigKey("quarkus.datasource.db-kind", "h2")
            .overrideConfigKey("quarkus.datasource.username", USER)
            .overrideConfigKey("quarkus.datasource.password", USER)
            .overrideConfigKey("quarkus.datasource.jdbc.url", URL)
            .setBeforeAllCustomizer(MovedNestedMigrationsTest::migrateLikeBefore22)
            .assertException(failure -> {
                assertThat(failure).hasStackTraceContaining("The Flyway migrations [" + TRACKING + "] in the folder"
                        + " shipping/tracking already ran for application module shipping (history table"
                        + " flyway_schema_history_shipping). From Quarkus Modulith 2.2 that folder belongs to the nested"
                        + " application module shipping.tracking, which would run them again with its own history table"
                        + " flyway_schema_history_shipping_tracking: move the files that already ran out of the folder"
                        + " shipping/tracking, as the Flyway row of \"Upgrading from 2.1 to 2.2\" in the Quarkus Modulith"
                        + " documentation describes");
                assertThat(query("SELECT ENTRY FROM MIGRATION_LOG ORDER BY ID"))
                        .containsExactly("root", "shipping", "tracking");
                assertThat(query("SELECT LOWER(TABLE_NAME) FROM INFORMATION_SCHEMA.TABLES"
                        + " WHERE LOWER(TABLE_NAME) LIKE 'flyway_schema_history%' ORDER BY TABLE_NAME"))
                        .containsExactly("flyway_schema_history", "flyway_schema_history_shipping");
            });

    /**
     * The root migration, then the migrations of {@code shipping} with every file below its folder, under the names
     * quarkus-flyway gives them.
     */
    static void migrateLikeBefore22() {
        migrate("flyway_schema_history", new StoredResource(ROOT, "flyway/root.sql"));
        migrate("flyway_schema_history_shipping", new StoredResource(SHIPPING, "flyway/shipping.sql"),
                new StoredResource(TRACKING, "flyway/tracking.sql"));
    }

    static void migrate(String table, LoadableResource... resources) {
        Flyway.configure().dataSource(URL, USER, USER)
                .table(table)
                .baselineVersion("0")
                .baselineOnMigrate(true)
                .resourceProvider(new StoredResources(resources))
                .javaMigrationClassProvider(List::of)
                .load()
                .migrate();
    }

    static List<String> query(String sql) {
        try (Connection connection = DriverManager.getConnection(URL, USER, USER);
                Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery(sql)) {
            List<String> values = new ArrayList<>();
            while (result.next()) {
                values.add(result.getString(1));
            }
            return values;
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void failsTheStartupWithoutRunningTheFilesAgain() {
    }
}
