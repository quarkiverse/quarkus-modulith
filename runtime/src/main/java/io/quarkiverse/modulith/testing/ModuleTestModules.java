package io.quarkiverse.modulith.testing;

import static java.util.Objects.isNull;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import io.quarkiverse.modulith.core.ApplicationModule;
import io.quarkiverse.modulith.core.ApplicationModules;
import io.quarkiverse.modulith.core.DependencyDepth;

/**
 * Which modules a module test starts. The build, which leaves the beans of the other modules out, and
 * {@code ApplicationModuleTestProfile} of {@code quarkus-modulith-junit}, which computes the entity packages before
 * the build, both ask this class, so that they agree.
 */
public final class ModuleTestModules {

    private ModuleTestModules() {
    }

    /**
     * @param module the module under test
     * @param depth how far to follow the dependencies
     * @param kind which dependencies to follow
     * @return the modules started because of the bootstrap mode, without the module under test, in discovery order
     */
    public static List<ApplicationModule> dependencies(ApplicationModules modules, ApplicationModule module,
            DependencyDepth depth, BootstrapDependencies kind) {
        if (kind == BootstrapDependencies.COMPONENTS) {
            return module.getBootstrapDependencies(modules, depth);
        }
        Map<String, ApplicationModule> found = new LinkedHashMap<>();
        Deque<ApplicationModule> queue = new ArrayDeque<>();
        if (depth != DependencyDepth.NONE) {
            queue.add(module);
        }
        while (!queue.isEmpty()) {
            List<ApplicationModule> added = referenced(modules, queue.poll())
                    .filter(it -> isNull(found.putIfAbsent(it.getName(), it))).toList();
            if (depth == DependencyDepth.ALL) {
                queue.addAll(added);
            }
        }
        found.remove(module.getName());
        return List.copyOf(found.values());
    }

    /**
     * @param extraModules the identifiers of the modules the test asks for in addition, unknown ones are left out
     * @return the started modules: the module under test, its dependencies, the extra and the shared modules
     */
    public static Set<ApplicationModule> started(ApplicationModules modules, ApplicationModule module,
            DependencyDepth depth, BootstrapDependencies kind, Collection<String> extraModules) {
        Set<ApplicationModule> started = new LinkedHashSet<>();
        started.add(module);
        started.addAll(dependencies(modules, module, depth, kind));
        extraModules.stream().flatMap(it -> modules.getModuleByName(it).stream()).forEach(started::add);
        started.addAll(modules.getSharedModules());
        return started;
    }

    /**
     * @return the base packages of the modules, sorted, each once
     */
    public static List<String> basePackages(Collection<ApplicationModule> modules) {
        return modules.stream().map(ApplicationModule::getBasePackage).distinct().sorted().toList();
    }

    private static Stream<ApplicationModule> referenced(ApplicationModules modules, ApplicationModule module) {
        return module.getDirectDependencies(modules).uniqueModules().stream()
                .sorted(Comparator.comparing(ApplicationModule::getName));
    }
}
