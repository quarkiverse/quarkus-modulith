package io.quarkiverse.modulith.flyway.deployment;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import jakarta.inject.Singleton;

import io.quarkiverse.modulith.deployment.ModuleModelBuildItem;
import io.quarkiverse.modulith.deployment.model.ModuleDescriptor;
import io.quarkiverse.modulith.deployment.model.ModuleModel;
import io.quarkiverse.modulith.deployment.moduletest.ExcludedModulesBuildItem;
import io.quarkiverse.modulith.flyway.runtime.FlywayModules;
import io.quarkiverse.modulith.flyway.runtime.FlywayModulesCreator;
import io.quarkiverse.modulith.flyway.runtime.MigrationLocations;
import io.quarkiverse.modulith.flyway.runtime.ModulithFlywayCustomizer;
import io.quarkus.arc.deployment.AdditionalBeanBuildItem;
import io.quarkus.arc.deployment.SyntheticBeanBuildItem;
import io.quarkus.datasource.common.runtime.DataSourceUtil;
import io.quarkus.deployment.annotations.BuildProducer;
import io.quarkus.deployment.annotations.BuildStep;
import io.quarkus.deployment.builditem.FeatureBuildItem;
import io.quarkus.flyway.runtime.FlywayBuildTimeConfig;
import io.quarkus.runtime.util.ClassPathUtils;

/**
 * Build steps of {@code quarkus-modulith-flyway}: orders the modules by their dependencies, leaves out the modules a
 * module test does not start, and hooks the module migrations into the Flyway instance of the default datasource.
 */
class FlywayProcessor {

    static final String FEATURE = "modulith-flyway";

    static final String CLASSPATH_PREFIX = "classpath:";
    static final String FILESYSTEM_PREFIX = "filesystem:";

    static final int MAX_IDENTIFIER_LENGTH = 40;
    static final Pattern MODULE_IDENTIFIER = Pattern.compile("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)*");

    @BuildStep
    FeatureBuildItem feature() {
        return new FeatureBuildItem(FEATURE);
    }

    @BuildStep(onlyIf = ModulithFlywayEnabled.class)
    void moduleMigrations(ModuleModelBuildItem model, ExcludedModulesBuildItem excluded, FlywayBuildTimeConfig flyway,
            BuildProducer<SyntheticBeanBuildItem> syntheticBeans, BuildProducer<AdditionalBeanBuildItem> beans) {
        List<String> modules = migrationOrder(Optional.ofNullable(model.getModel()), excluded);
        List<String> all = Optional.ofNullable(model.getModel()).map(ModuleModel::modules).orElse(List.of()).stream()
                .map(ModuleDescriptor::name).toList();
        List<String> locations = flyway.datasources().get(DataSourceUtil.DEFAULT_DATASOURCE_NAME).locations();
        ClassLoader classLoader = Thread.currentThread().getContextClassLoader();
        checkIdentifiers(modules, module -> hasMigrations(locations, module, MigrationLocations.nested(module, all),
                (folder, consumer) -> ClassPathUtils.consumeAsPaths(classLoader, folder, consumer)));
        syntheticBeans.produce(SyntheticBeanBuildItem.configure(FlywayModules.class)
                .scope(Singleton.class)
                .creator(FlywayModulesCreator.class)
                .param(FlywayModulesCreator.MODULES, modules.toArray(String[]::new))
                .param(FlywayModulesCreator.ALL, all.toArray(String[]::new))
                .done());
        beans.produce(AdditionalBeanBuildItem.unremovableOf(ModulithFlywayCustomizer.class));
    }

    /**
     * Module identifiers become folder names and suffixes of history table names, so the identifiers of modules with
     * migrations must be plain identifiers, with dots between the segments of a nested module, that fit the table name
     * limits of every database, and no two of them may get the same history table. Modules without migrations get no
     * history table, so their identifiers do not matter.
     *
     * @param hasMigrations tells whether a module has migration files
     */
    static void checkIdentifiers(List<String> modules, Predicate<String> hasMigrations) {
        List<String> migrated = modules.stream().filter(hasMigrations).toList();
        List<String> invalid = migrated.stream().filter(module -> module.length() > MAX_IDENTIFIER_LENGTH
                || !MODULE_IDENTIFIER.matcher(module).matches()).toList();
        if (!invalid.isEmpty()) {
            throw new IllegalStateException("Modules " + invalid + " cannot get their own Flyway history table: a module "
                    + "identifier used with quarkus.modulith.flyway.enabled must start with a letter and have at most "
                    + "40 letters, digits or underscores, with dots between the segments of a nested module. Change it "
                    + "with @ApplicationModule(id = ...).");
        }
        Map<String, List<String>> tables = migrated.stream()
                .collect(Collectors.groupingBy(module -> MigrationLocations.table("", module), TreeMap::new,
                        Collectors.toList()));
        List<List<String>> clashes = tables.values().stream().filter(sharing -> sharing.size() > 1).toList();
        if (!clashes.isEmpty()) {
            throw new IllegalStateException("Modules " + clashes + " would share a Flyway history table, since the dots "
                    + "of a module identifier become underscores in the table name. Change one of the identifiers with "
                    + "@ApplicationModule(id = ...).");
        }
    }

    /**
     * Looks for migration files the way quarkus-flyway collects them: in the folder of the module below each class path
     * location, SQL and Java migrations alike. File system locations are not migrated per module.
     *
     * @param nested the folders of the modules nested in the module, relative to its folder; their files belong to
     *        those modules
     * @return whether the folder of the module holds a file of its own below one of the locations
     */
    static boolean hasMigrations(List<String> locations, String module, List<String> nested, ClassPath classPath) {
        return locations.stream().map(FlywayProcessor::classPathFolder).flatMap(Optional::stream)
                .anyMatch(folder -> hasFiles(folder + MigrationLocations.folder(module), nested, classPath));
    }

    /**
     * @return the class path folder of a location, without the {@code classpath:} prefix and slashes at the ends,
     *         empty for a file system location
     */
    static Optional<String> classPathFolder(String location) {
        if (location.startsWith(FILESYSTEM_PREFIX)) {
            return Optional.empty();
        }
        String folder = location.startsWith(CLASSPATH_PREFIX) ? location.substring(CLASSPATH_PREFIX.length())
                : location;
        folder = folder.replaceAll("^/+", "").replaceAll("/+$", "");
        return Optional.of(folder.isEmpty() ? "" : folder + "/");
    }

    static boolean hasFiles(String folder, List<String> nested, ClassPath classPath) {
        AtomicBoolean found = new AtomicBoolean();
        try {
            classPath.consumeAsPaths(folder, path -> found.compareAndSet(false, containsFile(path, nested)));
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read the Flyway migrations in " + folder, e);
        }
        return found.get();
    }

    /**
     * @param nested the folders below the given one to leave out, relative to it
     */
    static boolean containsFile(Path folder, List<String> nested) {
        List<Path> excluded = nested.stream().map(folder::resolve).toList();
        try (Stream<Path> files = Files.walk(folder)) {
            return files.filter(file -> excluded.stream().noneMatch(file::startsWith)).anyMatch(Files::isRegularFile);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read the Flyway migrations in " + folder, e);
        }
    }

    /**
     * @return the names of the modules to migrate, every module after the modules it depends on, in model order
     *         otherwise; modules of a dependency cycle keep the model order
     */
    static List<String> migrationOrder(Optional<ModuleModel> model, ExcludedModulesBuildItem excluded) {
        List<ModuleDescriptor> pending = new ArrayList<>(model.map(ModuleModel::modules).orElse(List.of()));
        pending.removeIf(module -> excluded.getPackages().contains(module.basePackage()));
        Set<String> names = new LinkedHashSet<>();
        pending.forEach(module -> names.add(module.name()));
        Set<String> ordered = new LinkedHashSet<>();
        while (!pending.isEmpty()) {
            Optional<ModuleDescriptor> next = pending.stream()
                    .filter(module -> module.dependencies().stream()
                            .allMatch(dependency -> ordered.contains(dependency) || !names.contains(dependency)))
                    .findFirst();
            ModuleDescriptor module = next.orElse(pending.get(0));
            ordered.add(module.name());
            pending.remove(module);
        }
        return List.copyOf(ordered);
    }

    /**
     * Hands every class path directory or archive entry of a resource name to a consumer, like
     * {@link ClassPathUtils#consumeAsPaths(ClassLoader, String, Consumer)}.
     */
    @FunctionalInterface
    interface ClassPath {

        void consumeAsPaths(String resource, Consumer<Path> consumer) throws IOException;
    }
}
