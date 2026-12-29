package io.quarkiverse.modulith.flyway.runtime;

import java.util.List;

/**
 * The modules whose migrations run, in dependency order (dependencies first), computed at build time. Modules left
 * out of a module test are not in the list.
 *
 * @param identifiers the identifiers of the modules to migrate
 * @param all the identifiers of every module of the application, also those a module test leaves out: the folder of a
 *        module below the folder of another one, such as {@code shipping/tracking}, never belongs to the outer module
 */
public record FlywayModules(List<String> identifiers, List<String> all) {

    public FlywayModules {
        identifiers = List.copyOf(identifiers);
        all = List.copyOf(all);
    }
}
