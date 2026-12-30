package io.quarkiverse.modulith.flyway.runtime;

import java.util.Arrays;
import java.util.List;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.ClassProvider;
import org.flywaydb.core.api.Location;
import org.flywaydb.core.api.ResourceProvider;
import org.flywaydb.core.api.callback.Callback;
import org.flywaydb.core.api.callback.Context;
import org.flywaydb.core.api.callback.Event;
import org.flywaydb.core.api.configuration.Configuration;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.flywaydb.core.api.migration.JavaMigration;
import org.jboss.logging.Logger;

import io.quarkiverse.modulith.core.ApplicationModuleIdentifier;
import io.quarkiverse.modulith.flyway.MigrationFilter;

/**
 * Runs the migrations of each module after the root migrations, like Spring Modulith's
 * {@code SpringModulithFlywayMigrationStrategy}: a Flyway instance per module with the configuration of the root
 * migration, the module's folder below each original location ({@code a/b} for the module {@code a.b}), without the
 * folders of the modules nested in it, a history table named after the root one plus an underscore and the module
 * identifier, and a baseline at version 0 for schemas that already hold other modules' tables. Before that, a nested
 * module with migration files makes {@link OuterModuleHistory} read the history tables of the modules around it, which
 * fails the migration when one of them already ran these files: the migration filters are not asked for that.
 * <p>
 * Only {@code migrate} reaches the modules: {@code validate-at-start}, {@code repair-at-start} and
 * {@code Flyway#validate()}, {@code repair()} or {@code info()} cover the root history table only, so a changed module
 * migration shows on the next migration.
 */
public final class ModuleMigrations implements Callback {

    private static final Logger LOG = Logger.getLogger(ModuleMigrations.class);

    private final FlywayModules modules;
    private final Location[] locations;
    private final ResourceProvider resources;
    private final ClassProvider<JavaMigration> classes;
    private final List<MigrationFilter> filters;

    /**
     * @param modules the modules to migrate, in dependency order, and every module of the application
     * @param locations the configured locations, before they were narrowed to the root folder
     * @param resources the provider of every migration file of the configured locations
     * @param classes the provider of every Java migration of the configured locations
     * @param filters the filters every module must pass
     */
    public ModuleMigrations(FlywayModules modules, Location[] locations, ResourceProvider resources,
            ClassProvider<JavaMigration> classes, List<MigrationFilter> filters) {
        this.modules = modules;
        this.locations = locations.clone();
        this.resources = resources;
        this.classes = classes;
        this.filters = List.copyOf(filters);
    }

    @Override
    public boolean supports(Event event, Context context) {
        return event == Event.AFTER_MIGRATE;
    }

    @Override
    public boolean canHandleInTransaction(Event event, Context context) {
        return false;
    }

    @Override
    public void handle(Event event, Context context) {
        Configuration root = context.getConfiguration();
        // Before any module migrates, so the failure is this one and not the validation of the outer module
        for (String module : modules.identifiers()) {
            if (!OuterModuleHistory.outer(module, modules.all()).isEmpty()) {
                FluentConfiguration configuration = configuration(root, module);
                if (narrow(configuration, module)) {
                    OuterModuleHistory.check(module, modules.all(), configuration, root.getTable());
                }
            }
        }
        for (String module : modules.identifiers()) {
            FluentConfiguration configuration = configuration(root, module);
            boolean hasMigrations = narrow(configuration, module);
            Flyway flyway = configuration.load();
            ApplicationModuleIdentifier identifier = ApplicationModuleIdentifier.of(module);
            if (hasMigrations && filters.stream().allMatch(filter -> filter.shouldMigrate(identifier, flyway))) {
                LOG.debugf("Running the Flyway migrations of application module %s", module);
                flyway.migrate();
            }
        }
    }

    private FluentConfiguration configuration(Configuration root, String module) {
        return Flyway.configure()
                .configuration(root)
                .callbacks(Arrays.stream(root.getCallbacks())
                        .filter(callback -> !(callback instanceof ModuleMigrations))
                        .toArray(Callback[]::new))
                .locations(MigrationLocations.in(locations, MigrationLocations.folder(module)))
                .table(MigrationLocations.table(root.getTable(), module))
                .baselineVersion("0")
                .baselineOnMigrate(true);
    }

    private boolean narrow(FluentConfiguration configuration, String module) {
        return MigrationLocations.narrow(configuration, resources, classes,
                MigrationLocations.nested(module, modules.all()));
    }

    @Override
    public String getCallbackName() {
        return "Quarkus Modulith module migrations";
    }
}
