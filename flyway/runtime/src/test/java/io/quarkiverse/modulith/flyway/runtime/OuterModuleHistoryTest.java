package io.quarkiverse.modulith.flyway.runtime;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.junit.jupiter.api.Test;

import db.migration.shipping.V1__Shipments;
import db.migration.shipping.tracking.V1__Tracking;

class OuterModuleHistoryTest {

    @Test
    void findsTheModulesAroundAModuleFromTheOutermost() {
        // arrange
        List<String> all = List.of("shipping.tracking", "shipping", "shipping.tracking.events", "shipping_labels",
                "billing");

        // act
        List<String> aroundEvents = OuterModuleHistory.outer("shipping.tracking.events", all);
        List<String> aroundTracking = OuterModuleHistory.outer("shipping.tracking", all);
        List<String> aroundShipping = OuterModuleHistory.outer("shipping", all);
        List<String> aroundLabels = OuterModuleHistory.outer("shipping_labels", all);

        // assert
        assertThat(aroundEvents).containsExactly("shipping", "shipping.tracking");
        assertThat(aroundTracking).containsExactly("shipping");
        assertThat(aroundShipping).isEmpty();
        assertThat(aroundLabels).isEmpty();
    }

    @Test
    void namesTheMigrationsOfAModuleLikeItsHistoryTable() {
        // arrange
        FluentConfiguration nested = Flyway.configure().locations("classpath:db/migration/shipping/tracking");
        MigrationLocations.narrow(nested,
                new FixedResourceProvider(List.of(new NamedResource("db/migration/shipping/V1__shipments.sql"),
                        new NamedResource("db/migration/shipping/tracking/V2__events.sql"))),
                () -> List.of(V1__Shipments.class, V1__Tracking.class), List.of());

        // act
        Set<String> scripts = OuterModuleHistory.scripts(nested);

        // assert
        assertThat(scripts).containsExactlyInAnyOrder("db/migration/shipping/tracking/V2__events.sql",
                "db.migration.shipping.tracking.V1__Tracking");
    }

    @Test
    void namesTheModulesTheFolderAndTheUpgradeNote() {
        // act
        String message = OuterModuleHistory.message("shipping.tracking", "shipping", "history_shipping",
                "history_shipping_tracking", List.of("db/migration/shipping/tracking/V2__events.sql"));

        // assert
        assertThat(message).isEqualTo("The Flyway migrations [db/migration/shipping/tracking/V2__events.sql] in the"
                + " folder shipping/tracking already ran for application module shipping (history table"
                + " history_shipping). From Quarkus Modulith 2.2 that folder belongs to the nested application module"
                + " shipping.tracking, which would run them again with its own history table history_shipping_tracking:"
                + " move the files that already ran out of the folder shipping/tracking, as the Flyway row of"
                + " \"Upgrading from 2.1 to 2.2\" in the Quarkus Modulith documentation describes");
    }
}
