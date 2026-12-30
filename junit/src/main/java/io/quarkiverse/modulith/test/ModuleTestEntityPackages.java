package io.quarkiverse.modulith.test;

import static java.util.Objects.isNull;
import static java.util.Objects.nonNull;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.StreamSupport;

import org.eclipse.microprofile.config.Config;
import org.eclipse.microprofile.config.ConfigValue;
import org.jboss.logging.Logger;

import io.quarkiverse.modulith.core.ApplicationModule;
import io.quarkiverse.modulith.core.ApplicationModules;
import io.quarkiverse.modulith.core.ApplicationModulesFactory;
import io.quarkiverse.modulith.testing.BootstrapDependencies;
import io.quarkiverse.modulith.testing.ModuleTestModules;
import io.smallrye.config.PropertiesConfigSource;
import io.smallrye.config.PropertiesConfigSourceLoader;
import io.smallrye.config.SmallRyeConfigBuilder;

/**
 * Computes the packages of the Hibernate ORM entities of a module test before Quarkus builds the test application:
 * the base packages of the modules the test starts. The modules come from the module model, built like the build of
 * the test application builds it, and from {@link ModuleTestModules}, which that build asks too.
 */
final class ModuleTestEntityPackages {

    /**
     * The packages of the default persistence unit.
     */
    static final String PACKAGES = "quarkus.hibernate-orm.packages";

    /**
     * Tells the build that {@link #PACKAGES} was computed here, so that it checks it against its own module model.
     */
    static final String RESTRICT_ENTITIES = "quarkus.modulith.test.restrict-entities";

    static final String BASE_PACKAGE = "quarkus.modulith.base-package";
    static final String BOOTSTRAP_DEPENDENCIES = "quarkus.modulith.test.bootstrap-dependencies";

    /**
     * The ordinal Quarkus gives {@code application.properties} on the class path.
     */
    private static final int APPLICATION_PROPERTIES_ORDINAL = 250;

    /**
     * Above system properties, like the configuration of a test profile.
     */
    private static final int PROFILE_ORDINAL = 500;

    private static final String NAMED_PERSISTENCE_UNIT = "quarkus.hibernate-orm.\"";
    private static final String DEFAULT_PROFILE = "test";

    private static final Logger LOG = Logger.getLogger(ModuleTestEntityPackages.class);

    private ModuleTestEntityPackages() {
    }

    /**
     * What a module test profile asks for.
     *
     * @param testClass the class whose package locates the application
     * @param classLoader the class loader of the test classes
     * @param module the module under test, as identifier, package or type name
     * @param additionalPackages further entity packages, outside the started modules
     */
    record Request(Class<?> testClass, ClassLoader classLoader, String module, BootstrapMode mode,
            List<String> extraModules, List<String> additionalPackages) {
    }

    /**
     * Reads the configuration the test application will see, as far as it is known before Quarkus starts: the
     * configuration of the profile, system properties, environment variables, and {@code application.properties} and
     * {@code META-INF/microprofile-config.properties} on the class path.
     *
     * @param profile the configuration profile of the test profile, {@code null} for {@code test}
     */
    static Config config(ClassLoader classLoader, Map<String, String> profileConfig, String profile) {
        return new SmallRyeConfigBuilder()
                .forClassLoader(classLoader)
                .addDefaultSources()
                .addDefaultInterceptors()
                .withSources(PropertiesConfigSourceLoader.inClassPath("application.properties",
                        APPLICATION_PROPERTIES_ORDINAL, classLoader))
                .withSources(new PropertiesConfigSource(profileConfig, "module test profile", PROFILE_ORDINAL))
                .withProfile(Optional.ofNullable(profile).orElse(DEFAULT_PROFILE))
                .build();
    }

    /**
     * Logs why a module test does not restrict the entities.
     */
    static void logSkipped(String reason) {
        LOG.warn(reason);
    }

    /**
     * @param hibernateOrmPresent whether Hibernate ORM is on the class path
     * @param skipped receives, once, why the entities cannot be restricted
     * @return the packages to set as {@link #PACKAGES}, sorted, or empty when the entities cannot be restricted
     */
    static Optional<List<String>> resolve(Request request, Config config, boolean hibernateOrmPresent,
            Consumer<String> skipped) {
        Function<String, Optional<List<String>>> skip = reason -> {
            skipped.accept("The module test of %s maps the Hibernate ORM entities of all modules: %s"
                    .formatted(request.testClass().getName(), reason));
            return Optional.empty();
        };
        Optional<Optional<List<String>>> earlier = earlierAnswer(config);
        if (earlier.isPresent()) {
            return earlier.get();
        }
        Optional<String> obstacle = obstacle(config, hibernateOrmPresent);
        if (obstacle.isPresent()) {
            return skip.apply(obstacle.get());
        }
        ClassLoader classLoader = request.classLoader();
        Optional<ApplicationModules> modules;
        BootstrapDependencies kind;
        try {
            kind = config.getOptionalValue(BOOTSTRAP_DEPENDENCIES, BootstrapDependencies.class)
                    .orElse(BootstrapDependencies.ALL);
            modules = withContextClassLoader(classLoader, () -> modules(request, config, classLoader));
        } catch (RuntimeException e) {
            return skip.apply("the module model cannot be built: " + e);
        }
        if (modules.isEmpty()) {
            return skip.apply("no type annotated with @Modulith or @Modulithic encloses " + request.testClass().getName()
                    + " and " + BASE_PACKAGE + " is not set");
        }
        Optional<ApplicationModule> module = module(modules.get(), request.module());
        if (module.isEmpty()) {
            return skip.apply(request.module() + " does not match any module");
        }
        Set<String> packages = new LinkedHashSet<>(ModuleTestModules.basePackages(ModuleTestModules.started(
                modules.get(), module.get(), request.mode().getDepth(), kind, request.extraModules())));
        request.additionalPackages().stream().map(String::trim).filter(it -> !it.isEmpty()).forEach(packages::add);
        return Optional.of(packages.stream().sorted().toList());
    }

    /**
     * Quarkus asks a profile for its configuration twice: before it builds the test application, and again when it
     * starts it, when the first answer already is part of the configuration of the application. A value of
     * {@link #RESTRICT_ENTITIES} that does not come from the profile itself tells that the profile answered before:
     * {@code false} that it left the entities alone and said why, {@code true} that the packages of the same
     * configuration source are its own. That answer is given again, instead of taking the packages for some the
     * application configures, building the model once more or logging the reason twice.
     *
     * @return the first answer, empty when the profile was not asked before
     */
    private static Optional<Optional<List<String>>> earlierAnswer(Config config) {
        ConfigValue marker = config.getConfigValue(RESTRICT_ENTITIES);
        if (isNull(marker.getValue()) || marker.getSourceOrdinal() == PROFILE_ORDINAL) {
            return Optional.empty();
        }
        if (!Boolean.parseBoolean(marker.getValue())) {
            return Optional.of(Optional.empty());
        }
        ConfigValue packages = config.getConfigValue(PACKAGES);
        boolean own = nonNull(packages.getValue()) && packages.getSourceName().equals(marker.getSourceName());
        return own ? Optional.of(Optional.of(Arrays.stream(packages.getValue().split(",")).map(String::trim).toList()))
                : Optional.empty();
    }

    /**
     * @return why the entity packages must not be set, empty if they may
     */
    private static Optional<String> obstacle(Config config, boolean hibernateOrmPresent) {
        if (!hibernateOrmPresent) {
            return Optional.of("Hibernate ORM is not on the class path");
        }
        // The raw value: packages set to an expression this configuration cannot expand are set all the same
        if (nonNull(config.getConfigValue(PACKAGES).getRawValue())) {
            return Optional.of(PACKAGES + " is already set");
        }
        return StreamSupport.stream(config.getPropertyNames().spliterator(), false)
                .filter(it -> it.startsWith(NAMED_PERSISTENCE_UNIT)).sorted().findFirst()
                .map(it -> "the application configures a named persistence unit (" + it + ")");
    }

    /**
     * Builds the model like the build of a module test: with the registered {@link ApplicationModulesFactory} when the
     * application has a {@code @Modulith} type, else from the configured base package, else from that type.
     *
     * @return empty if the application cannot be located
     */
    private static Optional<ApplicationModules> modules(Request request, Config config, ClassLoader classLoader) {
        Optional<Class<?>> type = ApplicationModuleComponents.modulithType(request.testClass().getPackageName(),
                classLoader);
        Optional<ApplicationModulesFactory> factory = ApplicationModulesFactory.registered(classLoader);
        if (factory.isPresent() && type.isPresent()) {
            return Optional.of(factory.get().of(type.get()));
        }
        return config.getOptionalValue(BASE_PACKAGE, String.class).map(ApplicationModules::of)
                .or(() -> type.map(ApplicationModules::of));
    }

    /**
     * Finds the module like the build does: by identifier, then by a package, then by a type inside it.
     */
    private static Optional<ApplicationModule> module(ApplicationModules modules, String nameOrPackage) {
        return modules.getModuleByName(nameOrPackage)
                .or(() -> modules.getModuleForPackage(nameOrPackage))
                .or(() -> modules.getModuleForType(nameOrPackage));
    }

    /**
     * The model is read with the context class loader, which is not always the one of the test class.
     */
    private static <T> T withContextClassLoader(ClassLoader classLoader, Supplier<T> action) {
        Thread thread = Thread.currentThread();
        ClassLoader previous = thread.getContextClassLoader();
        thread.setContextClassLoader(classLoader);
        try {
            return action.get();
        } finally {
            thread.setContextClassLoader(previous);
        }
    }
}
