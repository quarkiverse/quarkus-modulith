package io.quarkiverse.modulith.flyway.deployment;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import java.util.List;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.agroal.api.AgroalDataSource;
import io.quarkiverse.modulith.flyway.deployment.fixtures.nested.shipping.Shipments;
import io.quarkiverse.modulith.flyway.deployment.fixtures.nested.shipping.tracking.Tracker;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * Only the nested module {@code shipping.tracking} has migrations: the module around it never gets a history table,
 * also not from the look into its history that precedes the migration of the nested module.
 */
public class NestedModuleAloneMigrationsTest {

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addPackage(Shipments.class.getPackage())
                    .addPackage(Tracker.class.getPackage()).addClass(MigrationLog.class)
                    .addAsResource("flyway/root.sql", "db/migration/__root/V1__log.sql")
                    .addAsResource("flyway/tracking.sql", "db/migration/shipping/tracking/V1__tracking.sql"))
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false")
            .overrideConfigKey("quarkus.modulith.base-package", "io.quarkiverse.modulith.flyway.deployment.fixtures.nested")
            .overrideConfigKey("quarkus.modulith.flyway.enabled", "true")
            .overrideConfigKey("quarkus.flyway.migrate-at-start", "true")
            .overrideConfigKey("quarkus.datasource.db-kind", "h2")
            .overrideConfigKey("quarkus.datasource.jdbc.url", "jdbc:h2:mem:nested-alone;DB_CLOSE_DELAY=-1");

    @Inject
    AgroalDataSource dataSource;

    @Test
    void migratesTheNestedModuleWithoutAHistoryTableOfTheModuleAroundIt() throws SQLException {
        // act
        List<String> historyTables = MigrationLog.historyTables(dataSource);
        List<String> entries = MigrationLog.entries(dataSource);

        // assert
        assertThat(historyTables).containsExactly("flyway_schema_history", "flyway_schema_history_shipping_tracking");
        assertThat(entries).containsExactly("root", "tracking");
    }
}
