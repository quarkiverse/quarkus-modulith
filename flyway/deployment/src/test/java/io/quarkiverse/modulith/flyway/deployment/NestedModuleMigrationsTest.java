package io.quarkiverse.modulith.flyway.deployment;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import java.util.List;

import jakarta.inject.Inject;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.agroal.api.AgroalDataSource;
import io.quarkiverse.modulith.flyway.deployment.fixtures.nested.shipping.Shipments;
import io.quarkiverse.modulith.flyway.deployment.fixtures.nested.shipping.tracking.Tracker;
import io.quarkiverse.modulith.flyway.runtime.FlywayModules;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * The nested module {@code shipping.tracking} has its migrations in {@code shipping/tracking}, a folder below the one
 * of the module {@code shipping}, which leaves them to it.
 */
public class NestedModuleMigrationsTest {

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addPackage(Shipments.class.getPackage())
                    .addPackage(Tracker.class.getPackage()).addClass(MigrationLog.class)
                    .addAsResource("flyway/root.sql", "db/migration/__root/V1__log.sql")
                    .addAsResource("flyway/shipping.sql", "db/migration/shipping/V1__shipping.sql")
                    .addAsResource("flyway/tracking.sql", "db/migration/shipping/tracking/V1__tracking.sql"))
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false")
            .overrideConfigKey("quarkus.modulith.base-package", "io.quarkiverse.modulith.flyway.deployment.fixtures.nested")
            .overrideConfigKey("quarkus.modulith.flyway.enabled", "true")
            .overrideConfigKey("quarkus.flyway.migrate-at-start", "true")
            .overrideConfigKey("quarkus.datasource.db-kind", "h2")
            .overrideConfigKey("quarkus.datasource.jdbc.url", "jdbc:h2:mem:nested-migrations;DB_CLOSE_DELAY=-1");

    @Inject
    AgroalDataSource dataSource;

    @Inject
    FlywayModules modules;

    @Inject
    Flyway flyway;

    @Test
    void migratesTheNestedModuleFromItsOwnFolderIntoItsOwnHistoryTable() throws SQLException {
        // act
        List<String> historyTables = MigrationLog.historyTables(dataSource);
        List<String> entries = MigrationLog.entries(dataSource);

        // assert
        assertThat(modules.identifiers()).containsExactly("shipping", "shipping.tracking");
        assertThat(modules.all()).containsExactly("shipping", "shipping.tracking");
        assertThat(historyTables).containsExactly("flyway_schema_history", "flyway_schema_history_shipping",
                "flyway_schema_history_shipping_tracking");
        assertThat(entries).containsExactly("root", "shipping", "tracking");
    }

    /**
     * The history table of {@code shipping} is there by now and holds none of the files of the nested module.
     */
    @Test
    void migratesAgainOverTheHistoryOfTheModuleAroundTheNestedOne() throws SQLException {
        // act
        int executed = flyway.migrate().migrationsExecuted;
        List<String> entries = MigrationLog.entries(dataSource);

        // assert
        assertThat(executed).isZero();
        assertThat(entries).containsExactly("root", "shipping", "tracking");
    }
}
