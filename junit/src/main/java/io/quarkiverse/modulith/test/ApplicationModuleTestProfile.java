package io.quarkiverse.modulith.test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

import io.quarkus.test.junit.QuarkusTestProfile;

/**
 * A test profile that starts one application module, and optionally its dependencies, instead of the whole
 * application. Beans of the other modules are left out at build time. Hibernate ORM entities of the other modules
 * stay mapped unless {@link #restrictEntities()} is on.
 * <p>
 * The settings come from an {@link ApplicationModuleTest} annotation on the profile class or on the closest class
 * enclosing it that has one, at any depth. {@code @Nested} test classes run with the profile of their outermost
 * class: Quarkus does not allow them a profile of their own. The settings can be overridden by the methods of this
 * class:
 *
 * <pre>
 * package com.acme.inventory;
 *
 * &#64;ApplicationModuleTest(BootstrapMode.DIRECT_DEPENDENCIES)
 * &#64;TestProfile(InventoryModuleTest.Profile.class)
 * class InventoryModuleTest {
 *
 *     public static class Profile extends ApplicationModuleTestProfile {
 *     }
 * }
 * </pre>
 *
 * Each profile triggers its own build and application start, so keep the number of profiles small.
 */
public abstract class ApplicationModuleTestProfile implements QuarkusTestProfile {

    /**
     * @return the module under test, as a module identifier or a package inside the module. Defaults to
     *         {@link ApplicationModuleTest#module()}, then to the package of the annotated class, then to the package
     *         of the profile class.
     */
    protected String module() {
        return annotation().map(ApplicationModuleTest::module).filter(it -> !it.isEmpty())
                .orElseGet(() -> annotatedClass().getPackageName());
    }

    /**
     * @return the bootstrap mode, by default the one of the annotation, otherwise {@link BootstrapMode#STANDALONE}
     */
    protected BootstrapMode bootstrapMode() {
        return annotation().map(ApplicationModuleTestProfile::mode).orElse(BootstrapMode.STANDALONE);
    }

    /**
     * @return identifiers of additional modules to start, by default {@link ApplicationModuleTest#extraIncludes()}
     */
    protected List<String> extraModules() {
        return annotation().map(it -> List.of(it.extraIncludes())).orElse(List.of());
    }

    /**
     * @return whether the build fails on any module rule violation, by default
     *         {@link ApplicationModuleTest#verifyAutomatically()}, otherwise {@code true}
     */
    protected boolean verifyAutomatically() {
        return annotation().map(ApplicationModuleTest::verifyAutomatically).orElse(true);
    }

    /**
     * Whether Hibernate ORM only maps the entities of the started modules, by default
     * {@link ApplicationModuleTest#restrictEntities()}, otherwise {@code false}. When on, the profile sets
     * {@code quarkus.hibernate-orm.packages} to the base packages of the module under test, of the dependencies the
     * bootstrap mode starts, and of the extra and the shared modules, plus {@link #additionalEntityPackages()}.
     * <p>
     * The packages are not set, and one line is logged, when Hibernate ORM is not on the class path, when
     * {@code quarkus.hibernate-orm.packages} is already set in {@link #additionalConfigOverrides()}, a system property,
     * an environment variable or {@code application.properties}, when the application configures a named persistence
     * unit, or when the module model cannot be built before Quarkus starts.
     * <p>
     * Entities in the application's base package itself and entities of libraries are left out unless their package
     * is one of the {@link #additionalEntityPackages()}. An association to an entity of a module that is not started
     * fails the start of Hibernate ORM: start that module, or leave this off.
     */
    protected boolean restrictEntities() {
        return annotation().map(ApplicationModuleTest::restrictEntities).orElse(false);
    }

    /**
     * @return packages whose entities Hibernate ORM maps in addition when {@link #restrictEntities()} is on, with
     *         their sub-packages, for example the package of a library's entities
     */
    protected List<String> additionalEntityPackages() {
        return List.of();
    }

    /**
     * @return further configuration for this test profile
     */
    protected Map<String, String> additionalConfigOverrides() {
        return Map.of();
    }

    @Override
    public final Map<String, String> getConfigOverrides() {
        Map<String, String> config = new HashMap<>(additionalConfigOverrides());
        config.put("quarkus.modulith.test.module", module());
        config.put("quarkus.modulith.test.bootstrap-mode", bootstrapMode().configValue());
        config.put("quarkus.modulith.test.verify-automatically", String.valueOf(verifyAutomatically()));
        if (!extraModules().isEmpty()) {
            config.put("quarkus.modulith.test.extra-modules", String.join(",", extraModules()));
        }
        if (restrictEntities()) {
            Optional<List<String>> packages = entityPackages(Map.copyOf(config));
            packages.ifPresent(it -> config.put(ModuleTestEntityPackages.PACKAGES, String.join(",", it)));
            config.put(ModuleTestEntityPackages.RESTRICT_ENTITIES, String.valueOf(packages.isPresent()));
        }
        return config;
    }

    /**
     * @param config the configuration of this profile so far
     * @return the packages of the entities to map, empty if the entities cannot be restricted
     */
    Optional<List<String>> entityPackages(Map<String, String> config) {
        Class<?> testClass = annotatedClass();
        return ModuleTestEntityPackages.resolve(
                new ModuleTestEntityPackages.Request(testClass, testClass.getClassLoader(), module(), bootstrapMode(),
                        extraModules(), Objects.requireNonNull(additionalEntityPackages(),
                                "additionalEntityPackages() must not return null!")),
                ModuleTestEntityPackages.config(testClass.getClassLoader(), config, getConfigProfile()),
                ClassPresence.isPresent(ClassPresence.HIBERNATE_ORM), ModuleTestEntityPackages::logSkipped);
    }

    static BootstrapMode mode(ApplicationModuleTest annotation) {
        return annotation.mode() != BootstrapMode.STANDALONE ? annotation.mode() : annotation.value();
    }

    private Optional<ApplicationModuleTest> annotation() {
        return Optional.ofNullable(annotatedClass().getAnnotation(ApplicationModuleTest.class));
    }

    /**
     * @return the profile class if it is annotated, else the closest class enclosing it that is annotated, else the
     *         profile class
     */
    private Class<?> annotatedClass() {
        Class<?> profile = getClass();
        return Stream.<Class<?>> iterate(profile, Objects::nonNull, Class::getEnclosingClass)
                .filter(it -> it.isAnnotationPresent(ApplicationModuleTest.class))
                .findFirst().orElse(profile);
    }
}
