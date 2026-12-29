package io.quarkiverse.modulith.deployment.docs;

import java.util.Collection;
import java.util.IllegalFormatException;
import java.util.List;
import java.util.Map;
import java.util.Set;

import io.quarkiverse.modulith.core.DependencyType;
import io.quarkiverse.modulith.docs.CanvasOptions;
import io.quarkiverse.modulith.docs.DiagramOptions;
import io.quarkiverse.modulith.docs.JMoleculesGroupings;
import io.quarkiverse.modulith.docs.SpringGroupings;
import io.quarkus.runtime.configuration.ConfigurationException;

/**
 * Turns {@code quarkus.modulith.docs.*} into documenter options.
 */
public final class DocsOptions {

    private static final String DIAGRAM = "quarkus.modulith.docs.diagram.";
    private static final String CANVAS = "quarkus.modulith.docs.canvas.";
    private static final String PLACEHOLDER = "%s";

    private DocsOptions() {
    }

    /**
     * @param modules the identifiers of the application's modules, which the excluded and target-only modules must
     *        be among
     * @throws ConfigurationException when a file name pattern or a module identifier is invalid
     */
    public static DiagramOptions diagram(DocsConfig.Diagram config, Collection<String> modules) {
        DiagramOptions options = DiagramOptions.defaults()
                .withStyle(config.style())
                .withDependencyDepth(config.dependencyDepth())
                .withElementsWithoutRelationships(config.elementsWithoutRelationships());
        for (Map.Entry<String, String> skinParam : config.skinParams().entrySet()) {
            options = options.withSkinParam(skinParam.getKey(), skinParam.getValue());
        }
        if (config.targetFileName().isPresent()) {
            options = options.withTargetFileName(fileNamePattern(DIAGRAM + "target-file-name",
                    config.targetFileName().get()));
        }
        if (config.exclusions().isPresent()) {
            Set<String> excluded = modules(DIAGRAM + "exclusions", config.exclusions().get(), modules);
            options = options.withExclusions(module -> excluded.contains(module.getName()));
        }
        if (config.targetOnly().isPresent()) {
            Set<String> targetOnly = modules(DIAGRAM + "target-only", config.targetOnly().get(), modules);
            options = options.withTargetOnly(module -> targetOnly.contains(module.getName()));
        }
        DiagramOptions result = options;
        return config.dependencyTypes()
                .map(types -> result.withDependencyTypes(types.toArray(DependencyType[]::new)))
                .orElse(result);
    }

    /**
     * @throws ConfigurationException when the file name pattern is invalid
     */
    public static CanvasOptions canvas(DocsConfig.Canvas config) {
        CanvasOptions options = switch (config.groupings()) {
            case QUARKUS -> CanvasOptions.defaults();
            case SPRING -> CanvasOptions.withoutDefaultGroupings().groupingBy(JMoleculesGroupings.getGroupings())
                    .groupingBy(SpringGroupings.getGroupings());
            case NONE -> CanvasOptions.withoutDefaultGroupings();
        };
        if (config.revealInternals()) {
            options = options.revealInternals();
        }
        if (config.revealEmptyLines()) {
            options = options.revealEmptyLines();
        }
        if (config.targetFileName().isPresent()) {
            options = options.withTargetFileName(fileNamePattern(CANVAS + "target-file-name",
                    config.targetFileName().get()));
        }
        return config.apiBase().map(options::withApiBase).orElse(options);
    }

    /**
     * The build writes each file below the documentation directory under the name the pattern gives it, so the
     * pattern must not lead out of that directory.
     */
    private static String fileNamePattern(String property, String pattern) {
        if (!pattern.contains(PLACEHOLDER)) {
            throw new ConfigurationException(property + " must contain the placeholder " + PLACEHOLDER
                    + " for the module identifier, but is '" + pattern + "'");
        }
        if (pattern.contains("/") || pattern.contains("\\")) {
            throw new ConfigurationException(property + " must be a file name without directories, but is '" + pattern
                    + "'. Change the directory with quarkus.modulith.docs.output-directory");
        }
        try {
            pattern.formatted(PLACEHOLDER);
        } catch (IllegalFormatException e) {
            throw new ConfigurationException(property + " must be a format string with the one placeholder "
                    + PLACEHOLDER + ", but is '" + pattern + "': " + e.getMessage(), e);
        }
        return pattern;
    }

    private static Set<String> modules(String property, List<String> configured, Collection<String> modules) {
        List<String> unknown = configured.stream().filter(it -> !modules.contains(it)).toList();
        if (!unknown.isEmpty()) {
            throw new ConfigurationException(property + " names " + unknown + ", which are no application modules. "
                    + "The modules are " + modules.stream().sorted().toList());
        }
        return Set.copyOf(configured);
    }

}
