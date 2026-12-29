package io.quarkiverse.modulith.flyway.runtime;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.flywaydb.core.api.Location;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MigrationLocationsTest {

    @Test
    void appendsTheModuleFolderToEveryLocation() {
        // arrange
        Location[] locations = { Location.fromPath("classpath:", "db/migration"),
                Location.fromPath("filesystem:", "/opt/migrations") };

        // act
        String[] moduleLocations = MigrationLocations.in(locations, "order_internal");

        // assert
        assertThat(moduleLocations).containsExactly("classpath:db/migration/order_internal",
                "filesystem:/opt/migrations/order_internal");
    }

    @ParameterizedTest
    @CsvSource({ "billing, billing, flyway_schema_history_billing",
            "shipping.tracking, shipping/tracking, flyway_schema_history_shipping_tracking",
            "a.b.c, a/b/c, flyway_schema_history_a_b_c" })
    void namesTheFolderAndTheHistoryTableOfAModule(String module, String folder, String table) {
        // act
        String actualFolder = MigrationLocations.folder(module);
        String actualTable = MigrationLocations.table("flyway_schema_history", module);

        // assert
        assertThat(actualFolder).isEqualTo(folder);
        assertThat(actualTable).isEqualTo(table);
    }

    @Test
    void findsTheFoldersOfTheModulesNestedInAModule() {
        // arrange
        List<String> all = List.of("shipping", "shipping.tracking", "shipping.tracking.events", "shipping_labels",
                "billing");

        // act
        List<String> ofShipping = MigrationLocations.nested("shipping", all);
        List<String> ofTracking = MigrationLocations.nested("shipping.tracking", all);
        List<String> ofBilling = MigrationLocations.nested("billing", all);

        // assert
        assertThat(ofShipping).containsExactly("tracking", "tracking/events");
        assertThat(ofTracking).containsExactly("events");
        assertThat(ofBilling).isEmpty();
    }
}
