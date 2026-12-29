package io.quarkiverse.modulith.flyway;

import java.util.Objects;

import org.flywaydb.core.Flyway;

import io.quarkiverse.modulith.core.ApplicationModuleIdentifier;

/**
 * Decides whether the migrations of a module run, like Spring Modulith's {@code MigrationFilter}. Declare CDI beans of
 * this type: a module is migrated only when every filter agrees. Modules without migration files and modules left out
 * of a module test are never migrated, and the filters are not asked about the root migrations, which always run.
 */
@FunctionalInterface
public interface MigrationFilter {

    /**
     * The filter that runs the migrations of every module.
     */
    MigrationFilter USE_ALL = (module, flyway) -> true;

    /**
     * @param module the module
     * @param flyway the Flyway instance configured for the module's migration folder and history table
     * @return whether to run the module's migrations
     */
    boolean shouldMigrate(ApplicationModuleIdentifier module, Flyway flyway);

    /**
     * @param that the filter to apply as well, must not be {@code null}
     * @return a filter that runs the migrations of a module when this filter and the given one both agree; the given
     *         one is not asked when this one declines
     * @throws IllegalArgumentException when the given filter is {@code null}
     */
    default MigrationFilter and(MigrationFilter that) {
        if (Objects.isNull(that)) {
            throw new IllegalArgumentException("MigrationFilter must not be null!");
        }
        return (module, flyway) -> shouldMigrate(module, flyway) && that.shouldMigrate(module, flyway);
    }
}
