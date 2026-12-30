package io.quarkiverse.modulith.flyway.runtime;

import java.util.Arrays;
import java.util.List;

import org.flywaydb.core.api.ClassProvider;
import org.flywaydb.core.api.Location;
import org.flywaydb.core.api.ResourceProvider;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.flywaydb.core.api.migration.JavaMigration;

/**
 * Narrows Flyway locations to a sub folder and limits the migrations to those in the narrowed locations.
 */
public final class MigrationLocations {

    /**
     * The folder of migrations that belong to no module.
     */
    public static final String ROOT = "__root";

    private MigrationLocations() {
    }

    /**
     * @return the folder of a module below a location: its identifier with a folder per segment, {@code a/b} for the
     *         module {@code a.b}, as in Spring Modulith
     */
    public static String folder(String module) {
        return module.replace('.', '/');
    }

    /**
     * Spring Modulith appends the identifier as it is, which gives a nested module a table name with a dot. Here the
     * dots become underscores, so the name stays a plain identifier in every database.
     *
     * @return the history table of a module: the configured one, an underscore and the module identifier with
     *         underscores for the dots
     */
    public static String table(String table, String module) {
        return table + "_" + module.replace('.', '_');
    }

    /**
     * @param all the identifiers of every module
     * @return the folders of the modules whose identifier starts with the given one and a dot, relative to the folder
     *         of the given module: {@code b} and {@code b/c} for {@code a} among {@code a}, {@code a.b} and
     *         {@code a.b.c}
     */
    public static List<String> nested(String module, List<String> all) {
        String prefix = module + ".";
        return all.stream().filter(other -> other.startsWith(prefix))
                .map(other -> folder(other.substring(prefix.length())))
                .toList();
    }

    /**
     * @param folder a folder below the locations, the {@link #folder(String) folder of a module} or {@link #ROOT};
     *        the customizer rejects wildcard locations
     * @return the locations with the folder appended
     */
    public static String[] in(Location[] locations, String folder) {
        return Arrays.stream(locations)
                .map(location -> location + "/" + folder)
                .toArray(String[]::new);
    }

    /**
     * Points the configuration's resource and Java migration providers at the migrations of its current locations,
     * taken from the providers of every migration.
     *
     * @param nested the folders below the current locations that belong to other modules, relative to them
     * @return whether there is at least one file in the locations
     */
    public static boolean narrow(FluentConfiguration configuration, ResourceProvider resources,
            ClassProvider<JavaMigration> classes, List<String> nested) {
        List<String> folders = Arrays.stream(configuration.getLocations())
                .map(location -> location.getRootPath() + "/")
                .toList();
        List<String> excluded = folders.stream()
                .flatMap(folder -> nested.stream().map(other -> folder + other + "/"))
                .toList();
        LocationResourceProvider narrowed = new LocationResourceProvider(resources, folders, excluded);
        configuration.resourceProvider(narrowed);
        configuration.javaMigrationClassProvider(new LocationClassProvider(classes, folders, excluded));
        return narrowed.hasFiles();
    }
}
