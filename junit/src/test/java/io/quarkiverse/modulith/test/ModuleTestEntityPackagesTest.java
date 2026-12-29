package io.quarkiverse.modulith.test;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.eclipse.microprofile.config.Config;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import io.quarkiverse.modulith.core.ApplicationModulesFactory;
import io.quarkiverse.modulith.test.ModuleTestEntityPackages.Request;
import io.quarkiverse.modulith.test.loose.LooseFixture;
import io.quarkiverse.modulith.test.started.shipping.Shipping;

class ModuleTestEntityPackagesTest {

    private static final String BASE = "io.quarkiverse.modulith.test.started";
    private static final String FACTORY_SERVICE = "META-INF/services/" + ApplicationModulesFactory.class.getName();
    private static final String APPLICATION_PROPERTIES = "application.properties";
    private static final String INCLUDE_TEST_CLASSES = "quarkus.modulith.verification.include-test-classes=true\n";
    private static final String SKIPPED = "The module test of %s maps the Hibernate ORM entities of all modules: ";

    @TempDir
    Path directory;

    private final Map<String, String> resources = new HashMap<>();
    private final Map<String, String> profileConfig = new HashMap<>();
    private final List<String> skipped = new ArrayList<>();

    @Test
    void mapsThePackagesOfTheStartedModulesAndTheAdditionalPackages() throws IOException {
        // arrange
        resources.put(FACTORY_SERVICE, FixtureModulesFactory.class.getName());
        Request request = request(Shipping.class, "shipping", BootstrapMode.ALL_DEPENDENCIES, List.of("audit"),
                List.of("com.acme.library"));

        // act
        Optional<List<String>> packages = resolve(request, true);

        // assert
        assertThat(packages).hasValue(List.of("com.acme.library", BASE + ".audit", BASE + ".catalog",
                BASE + ".inventory", BASE + ".order", BASE + ".shared", BASE + ".shipping"));
        assertThat(skipped).isEmpty();
    }

    @Test
    void followsTheConfiguredKindOfDependencies() throws IOException {
        // arrange
        resources.put(FACTORY_SERVICE, FixtureModulesFactory.class.getName());
        profileConfig.put("quarkus.modulith.test.bootstrap-dependencies", "components");
        Request request = request(Shipping.class, "inventory", BootstrapMode.DIRECT_DEPENDENCIES, List.of(), List.of());

        // act
        Optional<List<String>> packages = resolve(request, true);

        // assert
        assertThat(packages).hasValue(List.of(BASE + ".inventory", BASE + ".shared"));
    }

    @ParameterizedTest
    @ValueSource(strings = { "inventory", BASE + ".inventory", BASE + ".inventory.Inventory" })
    void findsTheModuleByIdentifierPackageAndTypeInTheModelOfTheModulithType(String module) throws IOException {
        // arrange
        resources.put(APPLICATION_PROPERTIES, INCLUDE_TEST_CLASSES);
        Request request = request(Shipping.class, module, BootstrapMode.DIRECT_DEPENDENCIES, List.of(), List.of());

        // act
        Optional<List<String>> packages = resolve(request, true);

        // assert
        assertThat(packages).hasValue(List.of(BASE + ".inventory", BASE + ".order", BASE + ".shared"));
    }

    @ParameterizedTest
    @ValueSource(booleans = { true, false })
    void buildsTheModelOfTheConfiguredBasePackageWithoutModulithType(boolean factoryRegistered) throws IOException {
        // arrange
        resources.put(APPLICATION_PROPERTIES, INCLUDE_TEST_CLASSES + "%test.quarkus.modulith.base-package=" + BASE);
        if (factoryRegistered) {
            resources.put(FACTORY_SERVICE, BrokenModulesFactory.class.getName());
        }
        Request request = request(LooseFixture.class, "order", BootstrapMode.STANDALONE, List.of(), List.of());

        // act
        Optional<List<String>> packages = resolve(request, true);

        // assert
        assertThat(packages).hasValue(List.of(BASE + ".order", BASE + ".shared"));
    }

    @Test
    void skipsWithoutHibernateOrm() throws IOException {
        // arrange
        resources.put(FACTORY_SERVICE, FixtureModulesFactory.class.getName());
        Request request = request(Shipping.class, "shipping", BootstrapMode.STANDALONE, List.of(), List.of());

        // act
        Optional<List<String>> packages = resolve(request, false);

        // assert
        assertThat(packages).isEmpty();
        assertThat(skipped).containsExactly(SKIPPED.formatted(Shipping.class.getName())
                + "Hibernate ORM is not on the class path");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "quarkus.hibernate-orm.packages=com.acme||quarkus.hibernate-orm.packages is already set",
            "|quarkus.hibernate-orm.packages=com.acme|quarkus.hibernate-orm.packages is already set",
            "|%test.quarkus.hibernate-orm.packages=com.acme|quarkus.hibernate-orm.packages is already set",
            "|quarkus.hibernate-orm.packages=${entity.packages}|quarkus.hibernate-orm.packages is already set",
            "|quarkus.hibernate-orm.\"users\".packages=com.acme.users|the application configures a named "
                    + "persistence unit (quarkus.hibernate-orm.\"users\".packages)",
            "|%test.quarkus.hibernate-orm.\"users\".packages=com.acme.users|the application configures a named "
                    + "persistence unit (quarkus.hibernate-orm.\"users\".packages)",
            "quarkus.hibernate-orm.\"users\".datasource=users||the application configures a named persistence unit "
                    + "(quarkus.hibernate-orm.\"users\".datasource)" })
    void neverOverridesThePackagesOfTheApplicationOrOfTheProfile(String profile, String application, String reason)
            throws IOException {
        // arrange
        resources.put(FACTORY_SERVICE, FixtureModulesFactory.class.getName());
        Optional.ofNullable(application).ifPresent(it -> resources.put(APPLICATION_PROPERTIES, it));
        Optional.ofNullable(profile).map(it -> it.split("=", 2)).ifPresent(it -> profileConfig.put(it[0], it[1]));
        Request request = request(Shipping.class, "shipping", BootstrapMode.STANDALONE, List.of(), List.of());

        // act
        Optional<List<String>> packages = resolve(request, true);

        // assert
        assertThat(packages).isEmpty();
        assertThat(skipped).containsExactly(SKIPPED.formatted(Shipping.class.getName()) + reason);
    }

    @Test
    void leavesOutBlankAdditionalPackages() throws IOException {
        // arrange
        resources.put(FACTORY_SERVICE, FixtureModulesFactory.class.getName());
        Request request = request(Shipping.class, "audit", BootstrapMode.STANDALONE, List.of(),
                List.of(" com.acme.library ", " ", ""));

        // act
        Optional<List<String>> packages = resolve(request, true);

        // assert
        assertThat(packages).hasValue(List.of("com.acme.library", BASE + ".audit", BASE + ".shared"));
    }

    @Test
    void keepsAllEntitiesWhenTheKindOfDependenciesIsNotOne() throws IOException {
        // arrange
        resources.put(FACTORY_SERVICE, FixtureModulesFactory.class.getName());
        profileConfig.put("quarkus.modulith.test.bootstrap-dependencies", "some");
        Request request = request(Shipping.class, "audit", BootstrapMode.STANDALONE, List.of(), List.of());

        // act
        Optional<List<String>> packages = resolve(request, true);

        // assert
        assertThat(packages).isEmpty();
        assertThat(skipped).singleElement().asString()
                .startsWith(SKIPPED.formatted(Shipping.class.getName()) + "the module model cannot be built: ")
                .contains("quarkus.modulith.test.bootstrap-dependencies");
    }

    @Test
    void givesItsFirstAnswerAgainWhenItIsPartOfTheConfigurationOfTheApplication() throws IOException {
        // arrange
        resources.put(APPLICATION_PROPERTIES, "quarkus.hibernate-orm.packages=com.acme.first, com.acme.shared\n"
                + "quarkus.modulith.test.restrict-entities=true");
        Request request = request(Shipping.class, "unknown", BootstrapMode.STANDALONE, List.of(), List.of());

        // act
        Optional<List<String>> packages = resolve(request, false);

        // assert
        assertThat(packages).hasValue(List.of("com.acme.first", "com.acme.shared"));
        assertThat(skipped).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "quarkus.hibernate-orm.packages=com.acme|quarkus.modulith.test.restrict-entities=true",
            "quarkus.modulith.test.restrict-entities=true|quarkus.hibernate-orm.packages=com.acme",
            "quarkus.hibernate-orm.packages=com.acme;quarkus.modulith.test.restrict-entities=true|",
            "quarkus.hibernate-orm.packages=com.acme;quarkus.modulith.test.restrict-entities=false|" })
    void doesNotTakeThePackagesOfTheProfileOrOfTheApplicationForItsFirstAnswer(String profile, String application)
            throws IOException {
        // arrange
        resources.put(FACTORY_SERVICE, FixtureModulesFactory.class.getName());
        Optional.ofNullable(application).ifPresent(it -> resources.put(APPLICATION_PROPERTIES, it.replace(';', '\n')));
        Optional.ofNullable(profile).stream().flatMap(it -> Arrays.stream(it.split(";"))).map(it -> it.split("=", 2))
                .forEach(it -> profileConfig.put(it[0], it[1]));
        Request request = request(Shipping.class, "audit", BootstrapMode.STANDALONE, List.of(), List.of());

        // act
        Optional<List<String>> packages = resolve(request, true);

        // assert
        assertThat(packages).isEmpty();
        assertThat(skipped).containsExactly(SKIPPED.formatted(Shipping.class.getName())
                + "quarkus.hibernate-orm.packages is already set");
    }

    @ParameterizedTest
    @ValueSource(strings = { "quarkus.modulith.test.restrict-entities=false",
            "quarkus.modulith.test.restrict-entities=false\nquarkus.hibernate-orm.packages=com.acme" })
    void staysSilentWhenItLeftTheEntitiesAloneBefore(String application) throws IOException {
        // arrange
        resources.put(FACTORY_SERVICE, FixtureModulesFactory.class.getName());
        resources.put(APPLICATION_PROPERTIES, application);
        Request request = request(Shipping.class, "audit", BootstrapMode.STANDALONE, List.of(), List.of());

        // act
        Optional<List<String>> packages = resolve(request, false);

        // assert
        assertThat(packages).isEmpty();
        assertThat(skipped).isEmpty();
    }

    @Test
    void computesThePackagesWhenOnlyTheMarkerIsConfigured() throws IOException {
        // arrange
        resources.put(FACTORY_SERVICE, FixtureModulesFactory.class.getName());
        resources.put(APPLICATION_PROPERTIES, "quarkus.modulith.test.restrict-entities=true");
        Request request = request(Shipping.class, "audit", BootstrapMode.STANDALONE, List.of(), List.of());

        // act
        Optional<List<String>> packages = resolve(request, true);

        // assert
        assertThat(packages).hasValue(List.of(BASE + ".audit", BASE + ".shared"));
    }

    @Test
    void ignoresThePackagesOfAnotherConfigurationProfile() throws IOException {
        // arrange
        resources.put(FACTORY_SERVICE, FixtureModulesFactory.class.getName());
        resources.put(APPLICATION_PROPERTIES, "%prod.quarkus.hibernate-orm.packages=com.acme");
        Request request = request(Shipping.class, "audit", BootstrapMode.STANDALONE, List.of(), List.of());

        // act
        Optional<List<String>> packages = resolve(request, true);

        // assert
        assertThat(packages).hasValue(List.of(BASE + ".audit", BASE + ".shared"));
    }

    @Test
    void readsTheConfigurationOfTheConfigurationProfileOfTheTestProfile() throws IOException {
        // arrange
        resources.put(APPLICATION_PROPERTIES, "%staging.quarkus.hibernate-orm.packages=com.acme");
        ClassLoader classLoader = classLoader();

        // act
        Config staging = ModuleTestEntityPackages.config(classLoader, Map.of(), "staging");
        Config test = ModuleTestEntityPackages.config(classLoader, Map.of(), null);

        // assert
        assertThat(staging.getOptionalValue(ModuleTestEntityPackages.PACKAGES, String.class)).hasValue("com.acme");
        assertThat(test.getOptionalValue(ModuleTestEntityPackages.PACKAGES, String.class)).isEmpty();
    }

    @Test
    void skipsWhenTheApplicationCannotBeLocated() throws IOException {
        // arrange
        resources.put(FACTORY_SERVICE, FixtureModulesFactory.class.getName());
        Request request = request(LooseFixture.class, "order", BootstrapMode.STANDALONE, List.of(), List.of());

        // act
        Optional<List<String>> packages = resolve(request, true);

        // assert
        assertThat(packages).isEmpty();
        assertThat(skipped).containsExactly(SKIPPED.formatted(LooseFixture.class.getName()) + "no type annotated with "
                + "@Modulith or @Modulithic encloses " + LooseFixture.class.getName()
                + " and quarkus.modulith.base-package is not set");
    }

    @Test
    void skipsForAnUnknownModule() throws IOException {
        // arrange
        resources.put(FACTORY_SERVICE, FixtureModulesFactory.class.getName());
        Request request = request(Shipping.class, "billing", BootstrapMode.STANDALONE, List.of(), List.of());

        // act
        Optional<List<String>> packages = resolve(request, true);

        // assert
        assertThat(packages).isEmpty();
        assertThat(skipped).containsExactly(SKIPPED.formatted(Shipping.class.getName())
                + "billing does not match any module");
    }

    @Test
    void skipsWhenTheModelCannotBeBuiltAndRestoresTheContextClassLoader() throws IOException {
        // arrange
        resources.put(FACTORY_SERVICE, BrokenModulesFactory.class.getName());
        Request request = request(Shipping.class, "shipping", BootstrapMode.STANDALONE, List.of(), List.of());
        ClassLoader before = Thread.currentThread().getContextClassLoader();

        // act
        Optional<List<String>> packages = resolve(request, true);

        // assert
        assertThat(packages).isEmpty();
        assertThat(skipped).containsExactly(SKIPPED.formatted(Shipping.class.getName()) + "the module model cannot be "
                + "built: java.lang.IllegalStateException: no model for StartedApplication");
        assertThat(Thread.currentThread().getContextClassLoader()).isSameAs(before);
    }

    private Optional<List<String>> resolve(Request request, boolean hibernateOrmPresent) {
        Config config = ModuleTestEntityPackages.config(request.classLoader(), profileConfig, null);
        return ModuleTestEntityPackages.resolve(request, config, hibernateOrmPresent, skipped::add);
    }

    private Request request(Class<?> testClass, String module, BootstrapMode mode, List<String> extraModules,
            List<String> additionalPackages) throws IOException {
        return new Request(testClass, classLoader(), module, mode, extraModules, additionalPackages);
    }

    /**
     * @return the class loader of the tests with the resources of this test on top
     */
    private ClassLoader classLoader() throws IOException {
        Map<String, URL> urls = new HashMap<>();
        for (Map.Entry<String, String> resource : resources.entrySet()) {
            Path file = directory.resolve(resource.getKey().replace('/', '_'));
            Files.writeString(file, resource.getValue());
            urls.put(resource.getKey(), file.toUri().toURL());
        }
        return new OverlayResourcesClassLoader(ModuleTestEntityPackagesTest.class.getClassLoader(), urls);
    }
}
