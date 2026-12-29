package io.quarkiverse.modulith.flyway.runtime;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.callback.Callback;
import org.flywaydb.core.api.configuration.Configuration;
import org.flywaydb.core.api.resource.LoadableResource;

/**
 * Protects a database that was migrated before 2.2, when the files in the folder of a nested module, such as
 * {@code shipping/tracking}, ran as migrations of the module around it. They now belong to the nested module, whose
 * new history table knows nothing about them, so they would run a second time. The history table of each module
 * around a nested one is therefore read before any module migrates, and the migration fails when it already holds a
 * file of the nested module.
 * <p>
 * The history tables are only read, and only for nested modules with migration files: an application without them
 * pays nothing, and a missing history table counts as an empty one.
 */
final class OuterModuleHistory {

    private OuterModuleHistory() {
    }

    /**
     * @param all the identifiers of every module
     * @return the modules around the given one, the outermost first: {@code a} and {@code a.b} for {@code a.b.c}
     */
    static List<String> outer(String module, List<String> all) {
        return all.stream().filter(other -> module.startsWith(other + "."))
                .sorted()
                .toList();
    }

    /**
     * @param nested the Flyway configuration of the nested module, narrowed to its migrations
     * @return the names Flyway records in a history table for the migrations of the nested module: the path of a
     *         file as quarkus-flyway resolves it, and the class name of a Java migration
     */
    static Set<String> scripts(Configuration nested) {
        Stream<String> files = nested.getResourceProvider().getResources("", new String[] { "" }).stream()
                .map(LoadableResource::getRelativePath);
        Stream<String> classes = nested.getJavaMigrationClassProvider().getClasses().stream()
                .map(Class::getName);
        return Stream.concat(files, classes).collect(Collectors.toSet());
    }

    /**
     * @param module a nested module with migration files
     * @param all the identifiers of every module
     * @param nested the Flyway configuration of the nested module, narrowed to its migrations
     * @param table the history table of the root migrations
     * @throws IllegalStateException when the history table of a module around the given one holds one of its
     *         migrations
     */
    static void check(String module, List<String> all, Configuration nested, String table) {
        Set<String> scripts = scripts(nested);
        for (String outer : outer(module, all)) {
            String outerTable = MigrationLocations.table(table, outer);
            Flyway history = Flyway.configure().configuration(nested)
                    .table(outerTable)
                    .callbacks(new Callback[0])
                    .load();
            List<String> applied = Arrays.stream(history.info().applied()).map(MigrationInfo::getScript)
                    .filter(scripts::contains)
                    .sorted()
                    .toList();
            if (!applied.isEmpty()) {
                throw new IllegalStateException(message(module, outer, outerTable,
                        MigrationLocations.table(table, module), applied));
            }
        }
    }

    static String message(String module, String outer, String outerTable, String nestedTable, List<String> applied) {
        return "The Flyway migrations " + applied + " in the folder " + MigrationLocations.folder(module)
                + " already ran for application module " + outer + " (history table " + outerTable + "). From Quarkus"
                + " Modulith 2.2 that folder belongs to the nested application module " + module + ", which would run"
                + " them again with its own history table " + nestedTable + ": move the files that already ran out of"
                + " the folder " + MigrationLocations.folder(module) + ", as the Flyway row of \"Upgrading from 2.1 to"
                + " 2.2\" in the Quarkus Modulith documentation describes";
    }
}
