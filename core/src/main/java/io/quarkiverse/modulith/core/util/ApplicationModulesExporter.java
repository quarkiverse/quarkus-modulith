package io.quarkiverse.modulith.core.util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

import io.quarkiverse.modulith.core.AllowedDependencies;
import io.quarkiverse.modulith.core.AllowedDependency;
import io.quarkiverse.modulith.core.ApplicationModule;
import io.quarkiverse.modulith.core.ApplicationModules;
import io.quarkiverse.modulith.core.DependencyType;
import io.quarkiverse.modulith.core.JavaType;
import io.quarkiverse.modulith.core.ModuleBean;

/**
 * Exports the module model as JSON in Spring Modulith's {@code application-modules.json} format. Quarkus Modulith
 * writes the full form to {@code META-INF/quarkus-modulith/application-modules.json} at build time.
 */
public final class ApplicationModulesExporter {

    /**
     * Where the build puts the exported model in the application.
     */
    public static final String DEFAULT_LOCATION = "META-INF/quarkus-modulith/application-modules.json";

    private static final List<String> INITIALIZERS = List.of("io.quarkiverse.modulith.ApplicationModuleInitializer",
            "org.springframework.modulith.ApplicationModuleInitializer");

    static final String USAGE = "Usage: ApplicationModulesExporter <base package> [output file]";

    private final ApplicationModules modules;

    public ApplicationModulesExporter(ApplicationModules modules) {
        this.modules = modules;
    }

    /**
     * Writes the full JSON of the modules of a package, to the file named by the second argument if there is one,
     * otherwise to standard output.
     *
     * @param args the base package, and optionally the output file
     * @throws IllegalArgumentException with the usage if no base package is given
     */
    public static void main(String[] args) throws IOException {
        if (args.length == 0) {
            throw new IllegalArgumentException(USAGE);
        }
        String output = new ApplicationModulesExporter(ApplicationModules.of(args[0])).toFullJson();
        if (args.length == 1) {
            System.out.println(output);
        } else {
            Files.writeString(Path.of(args[1]), output);
        }
    }

    /**
     * @return the modules with their names, base package, nesting, type, allowed and actual dependencies
     */
    public String toJson() {
        return Json.toString(toMap(false));
    }

    /**
     * @return {@link #toJson()} plus the named interfaces and the initializers of each module
     */
    public String toFullJson() {
        return Json.toString(toMap(true));
    }

    private Map<String, Object> toMap(boolean full) {
        Map<String, Object> result = new LinkedHashMap<>();
        modules.forEach(it -> result.put(it.getName(), toInfo(it, full)));
        return result;
    }

    private Map<String, Object> toInfo(ApplicationModule module, boolean full) {
        List<ApplicationModule> shared = modules.getSharedModules();
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("displayName", module.getDisplayName());
        json.put("basePackage", module.getBasePackage());
        modules.getParentOf(module).ifPresent(it -> json.put("parent", it.getName()));
        json.put("nested", modules.getNestedModules(module).stream().map(ApplicationModule::getName).toList());
        json.put("type", module.isOpen() ? "open" : "closed");
        json.put("shared", shared.contains(module));
        if (full) {
            Map<String, Object> namedInterfaces = new TreeMap<>();
            module.getNamedInterfaceDetails().forEach(it -> namedInterfaces.put(it.getName(),
                    it.asJavaTypes().map(JavaType::getName).collect(Collectors.toCollection(TreeSet::new))));
            json.put("namedInterfaces", namedInterfaces);
            json.put("initializers", module.getBeans().stream().map(ModuleBean::getType)
                    .filter(type -> INITIALIZERS.stream().anyMatch(type::isAssignableTo))
                    .map(JavaType::getName).toList());
        }
        allowedDependencies(modules, module).ifPresent(it -> json.put("allowedDependencies", it));
        Map<String, Set<DependencyType>> dependencies = new TreeMap<>();
        module.getDirectDependencies(modules).stream().forEach(it -> dependencies
                .computeIfAbsent(it.getTargetModule().getName(), key -> EnumSet.noneOf(DependencyType.class))
                .add(it.getDependencyType()));
        json.put("dependencies", dependencies.entrySet().stream()
                .map(it -> dependency(it.getKey(), withoutDefaultIfOthersPresent(it.getValue())))
                .toList());
        return json;
    }

    private static Map<String, Object> dependency(String target, Set<DependencyType> types) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("target", target);
        json.put("types", types);
        return json;
    }

    /**
     * The {@code allowedDependencies} entry of a module, as Spring Modulith 2.2 exports it. Every writer of the
     * format uses this method, so that they agree.
     *
     * @param modules the modules of the application
     * @param module the module to list the allowed dependencies of
     * @return the allowed dependencies without the shared modules, the wildcards expanded into the interfaces they
     *         stand for; empty when the module allows any dependency, or none and no shared module either. The
     *         declarations as written when one of them is invalid.
     */
    public static Optional<List<String>> allowedDependencies(ApplicationModules modules, ApplicationModule module) {
        Objects.requireNonNull(modules, "ApplicationModules must not be null!");
        Objects.requireNonNull(module, "ApplicationModule must not be null!");
        List<ApplicationModule> shared = modules.getSharedModules();
        try {
            AllowedDependencies allowed = module.getAllowedDependencies(modules);
            return allowed.isEmpty() ? Optional.empty()
                    : Optional.of(allowed.stream()
                            .filter(it -> !shared.contains(it.getTargetModule()))
                            .map(AllowedDependency::toString)
                            .toList());
        } catch (IllegalArgumentException e) {
            return module.getAllowedDependencies();
        }
    }

    private static Set<DependencyType> withoutDefaultIfOthersPresent(Set<DependencyType> types) {
        if (types.stream().anyMatch(it -> it != DependencyType.DEFAULT)) {
            types.remove(DependencyType.DEFAULT);
        }
        return types;
    }
}
