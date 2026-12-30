package io.quarkiverse.modulith.flyway.runtime;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Collection;
import java.util.List;

import org.flywaydb.core.api.ClassProvider;
import org.flywaydb.core.api.migration.JavaMigration;
import org.flywaydb.core.api.resource.LoadableResource;
import org.junit.jupiter.api.Test;

import db.migration.billing.V2__Backfill;
import db.migration.shipping.V1__Shipments;
import db.migration.shipping.tracking.V1__Tracking;

class LocationProvidersTest {

    private static final LoadableResource ROOT = new NamedResource("db/migration/__root/V1__log.sql");
    private static final LoadableResource BILLING = new NamedResource("db/migration/billing/V1__lines.sql");
    private static final LoadableResource BILLING_SPLIT = new NamedResource("db/migration/billing_split/V1__x.sql");
    private static final FixedResourceProvider ALL = new FixedResourceProvider(List.of(ROOT, BILLING, BILLING_SPLIT));

    @Test
    void keepsTheResourcesOfTheFolders() {
        // arrange
        LocationResourceProvider billing = new LocationResourceProvider(ALL, List.of("db/migration/billing/"),
                List.of());
        LocationResourceProvider audit = new LocationResourceProvider(ALL, List.of("db/migration/audit/"),
                List.of());

        // act
        Collection<LoadableResource> resources = billing.getResources("V", new String[] { ".sql" });
        LoadableResource byName = billing.getResource("db/migration/billing/V1__lines.sql");

        // assert
        assertThat(resources).containsExactly(BILLING);
        assertThat(byName).isSameAs(BILLING);
        assertThat(billing.hasFiles()).isTrue();
        assertThat(audit.hasFiles()).isFalse();
    }

    @Test
    void keepsTheJavaMigrationsOfTheFolders() {
        // arrange
        ClassProvider<JavaMigration> all = () -> List.of(V2__Backfill.class, V1__Shipments.class);

        // act
        Collection<Class<? extends JavaMigration>> classes = new LocationClassProvider(all,
                List.of("db/migration/billing/"), List.of()).getClasses();

        // assert
        assertThat(classes).containsExactly(V2__Backfill.class);
    }

    @Test
    void leavesTheResourcesOfNestedModulesToThem() {
        // arrange
        LoadableResource shipping = new NamedResource("db/migration/shipping/V1__shipments.sql");
        LoadableResource tracking = new NamedResource("db/migration/shipping/tracking/V1__events.sql");
        LoadableResource trackingNotes = new NamedResource("db/migration/shipping/tracking_notes/V2__notes.sql");
        FixedResourceProvider all = new FixedResourceProvider(List.of(ROOT, shipping, tracking, trackingNotes));
        LocationResourceProvider outer = new LocationResourceProvider(all, List.of("db/migration/shipping/"),
                List.of("db/migration/shipping/tracking/"));
        LocationResourceProvider nested = new LocationResourceProvider(all, List.of("db/migration/shipping/tracking/"),
                List.of());
        LocationResourceProvider onlyNested = new LocationResourceProvider(new FixedResourceProvider(List.of(tracking)),
                List.of("db/migration/shipping/"), List.of("db/migration/shipping/tracking/"));

        // act
        Collection<LoadableResource> ofOuter = outer.getResources("V", new String[] { ".sql" });
        Collection<LoadableResource> ofNested = nested.getResources("V", new String[] { ".sql" });

        // assert
        assertThat(ofOuter).containsExactly(shipping, trackingNotes);
        assertThat(ofNested).containsExactly(tracking);
        assertThat(onlyNested.hasFiles()).isFalse();
    }

    @Test
    void leavesTheJavaMigrationsOfNestedModulesToThem() {
        // arrange
        ClassProvider<JavaMigration> all = () -> List.of(V2__Backfill.class, V1__Shipments.class, V1__Tracking.class);

        // act
        Collection<Class<? extends JavaMigration>> ofOuter = new LocationClassProvider(all,
                List.of("db/migration/shipping/"), List.of("db/migration/shipping/tracking/")).getClasses();
        Collection<Class<? extends JavaMigration>> ofNested = new LocationClassProvider(all,
                List.of("db/migration/shipping/tracking/"), List.of()).getClasses();

        // assert
        assertThat(ofOuter).containsExactly(V1__Shipments.class);
        assertThat(ofNested).containsExactly(V1__Tracking.class);
    }
}
