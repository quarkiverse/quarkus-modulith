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
import io.quarkiverse.modulith.flyway.runtime.FlywayModules;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * A module test of {@code shipping} leaves the nested module {@code shipping.tracking} out. Its migrations lie below
 * the folder of {@code shipping}, which must not run them in its place.
 */
public class NestedModuleLeftOutMigrationsTest {

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addPackage(Shipments.class.getPackage())
                    .addPackage(Tracker.class.getPackage()).addClass(MigrationLog.class)
                    .addAsResource("flyway/root.sql", "db/migration/__root/V1__log.sql")
                    .addAsResource("flyway/shipping.sql", "db/migration/shipping/V1__shipping.sql")
                    .addAsResource("flyway/tracking.sql", "db/migration/shipping/tracking/V1__tracking.sql"))
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false")
            .overrideConfigKey("quarkus.modulith.base-package", "io.quarkiverse.modulith.flyway.deployment.fixtures.nested")
            .overrideConfigKey("quarkus.modulith.test.module", "shipping")
            .overrideConfigKey("quarkus.modulith.flyway.enabled", "true")
            .overrideConfigKey("quarkus.flyway.migrate-at-start", "true")
            .overrideConfigKey("quarkus.datasource.db-kind", "h2")
            .overrideConfigKey("quarkus.datasource.jdbc.url", "jdbc:h2:mem:nested-left-out;DB_CLOSE_DELAY=-1");

    @Inject
    AgroalDataSource dataSource;

    @Inject
    FlywayModules modules;

    @Test
    void leavesTheMigrationsOfTheNestedModuleOut() throws SQLException {
        // act
        List<String> historyTables = MigrationLog.historyTables(dataSource);
        List<String> entries = MigrationLog.entries(dataSource);

        // assert
        assertThat(modules.identifiers()).containsExactly("shipping");
        assertThat(modules.all()).containsExactly("shipping", "shipping.tracking");
        assertThat(historyTables).containsExactly("flyway_schema_history", "flyway_schema_history_shipping");
        assertThat(entries).containsExactly("root", "shipping");
    }
}
