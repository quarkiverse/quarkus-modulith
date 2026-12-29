package io.quarkiverse.modulith.core.par;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.quarkiverse.modulith.core.ApplicationModule;
import io.quarkiverse.modulith.core.ApplicationModules;
import io.quarkiverse.modulith.core.ClassLocations;
import io.quarkiverse.modulith.core.par.advanced.AdvancedApplication;
import io.quarkiverse.modulith.core.par.annotated.AnnotatedApplication;
import io.quarkiverse.modulith.core.par.arranged.ArrangedApplication;
import io.quarkiverse.modulith.core.par.beans.BeansApplication;
import io.quarkiverse.modulith.core.par.boot.BootApplication;
import io.quarkiverse.modulith.core.par.bootfqn.BootFqnApplication;
import io.quarkiverse.modulith.core.par.custom.CustomApplication;
import io.quarkiverse.modulith.core.par.cycle.CycleApplication;
import io.quarkiverse.modulith.core.par.explicit.ExplicitApplication;
import io.quarkiverse.modulith.core.par.fqn.FqnApplication;
import io.quarkiverse.modulith.core.par.interfaces.InterfacesApplication;
import io.quarkiverse.modulith.core.par.jmolecules.JmoleculesApplication;
import io.quarkiverse.modulith.core.par.nested.NestedApplication;
import io.quarkiverse.modulith.core.par.open.OpenApplication;
import io.quarkiverse.modulith.core.par.propagate.PropagateApplication;
import io.quarkiverse.modulith.core.par.samename.SameNameApplication;
import io.quarkiverse.modulith.core.par.shapes.ShapesApplication;
import io.quarkiverse.modulith.core.par.shared.SharedApplication;
import io.quarkiverse.modulith.core.par.simple.SimpleApplication;
import io.quarkiverse.modulith.core.par.strategy.QuarkusArrangingStrategy;
import io.quarkiverse.modulith.core.par.strategy.QuarkusModulesStrategy;
import io.quarkiverse.modulith.core.par.strategy.SpringArrangingStrategy;
import io.quarkiverse.modulith.core.par.strategy.SpringModulesStrategy;
import io.quarkiverse.modulith.core.par.wildcards.WildcardsApplication;
import io.quarkiverse.modulith.core.util.ApplicationModulesExporter;

/**
 * Builds the model of each fixture with Spring Modulith 2.2.0 and with Quarkus Modulith and compares modules, named
 * interfaces, dependencies with their types, violations, allowed dependencies, events, aggregate roots, value types
 * and beans.
 */
@ResourceLock(Resources.SYSTEM_PROPERTIES)
class SpringModulithParityTest {

    private static final Pattern ALLOWED_DEPENDENCIES = Pattern.compile("\"allowedDependencies\":\\[[^\\]]*\\]");

    @AfterEach
    void clearProperties() {
        System.clearProperty("spring.modulith.detection-strategy");
        System.clearProperty("quarkus.modulith.detection-strategy");
        System.clearProperty("quarkus.modulith.verification.allow-field-injection");
    }

    static Stream<Arguments> fixtures() {
        return Stream.of(
                Arguments.of(SimpleApplication.class, "", ""),
                Arguments.of(AdvancedApplication.class, "", ""),
                Arguments.of(NestedApplication.class, "", ""),
                Arguments.of(OpenApplication.class, "", ""),
                Arguments.of(SharedApplication.class, "", ""),
                Arguments.of(ExplicitApplication.class, "", ""),
                Arguments.of(InterfacesApplication.class, "", ""),
                Arguments.of(PropagateApplication.class, "", ""),
                Arguments.of(AnnotatedApplication.class, "explicitly-annotated", "explicitly-annotated"),
                Arguments.of(CustomApplication.class, SpringModulesStrategy.class.getName(),
                        QuarkusModulesStrategy.class.getName()),
                Arguments.of(JmoleculesApplication.class, "", ""),
                Arguments.of(CycleApplication.class, "", ""),
                Arguments.of(FqnApplication.class, "", ""),
                Arguments.of(BeansApplication.class, "", ""),
                Arguments.of(ShapesApplication.class, "", ""),
                Arguments.of(SameNameApplication.class, "", ""),
                Arguments.of(BootApplication.class, "", ""),
                Arguments.of(BootFqnApplication.class, "", ""),
                Arguments.of(WildcardsApplication.class, "", ""),
                Arguments.of(ArrangedApplication.class, SpringArrangingStrategy.class.getName(),
                        QuarkusArrangingStrategy.class.getName()));
    }

    static Stream<Arguments> systemNames() {
        return Stream.of(
                Arguments.of(BootApplication.class, "Boot Shop", List.of("kernel")),
                Arguments.of(BootFqnApplication.class, "BootFqnApplication", List.of()),
                Arguments.of(AdvancedApplication.class, "Advanced Shop", List.of()),
                Arguments.of(SharedApplication.class, "SharedApplication", List.of("kernel")));
    }

    @ParameterizedTest
    @MethodSource("fixtures")
    void quarkusModulithBuildsTheModelSpringModulithBuilds(Class<?> application, String springStrategy,
            String quarkusStrategy) {
        // arrange
        System.setProperty("spring.modulith.detection-strategy", springStrategy);
        System.setProperty("quarkus.modulith.detection-strategy", quarkusStrategy);
        System.setProperty("quarkus.modulith.verification.allow-field-injection", "false");

        // act
        ModelSnapshot spring = SpringSnapshots.of(application);
        ModelSnapshot quarkus = QuarkusSnapshots.of(application);

        // assert
        assertThat(quarkus.modules()).isEqualTo(spring.modules()).isNotEmpty();
        assertThat(quarkus.namedInterfaces()).isEqualTo(spring.namedInterfaces());
        assertThat(quarkus.dependencies()).isEqualTo(spring.dependencies());
        assertThat(quarkus.violations()).isEqualTo(spring.violations());
        assertThat(quarkus.details()).isEqualTo(spring.details());
    }

    @ParameterizedTest
    @MethodSource("systemNames")
    void readsTheSystemNameAndSharedModulesSpringModulithReads(Class<?> application, String systemName,
            List<String> sharedModules) {
        // act
        org.springframework.modulith.core.ApplicationModules spring = org.springframework.modulith.core.ApplicationModules
                .of(application, location -> true);
        ApplicationModules quarkus = ApplicationModules.of(application, ClassLocations.ALL);

        // assert
        assertThat(spring.getSystemName()).hasValue(systemName);
        assertThat(spring.getSharedModules()).extracting(it -> it.getIdentifier().toString())
                .containsExactlyElementsOf(sharedModules);
        assertThat(quarkus.getSystemName()).isEqualTo(systemName);
        assertThat(quarkus.getSharedModules()).extracting(ApplicationModule::getName)
                .containsExactlyElementsOf(sharedModules);
    }

    @Test
    void readsTheAttributesOfSpringsModulithAndTheNamedInterfaceOfAPackageInfoType() {
        // arrange
        String boot = BootApplication.class.getPackageName() + ".";

        // act
        ModelSnapshot spring = SpringSnapshots.of(BootApplication.class);
        ModelSnapshot quarkus = QuarkusSnapshots.of(BootApplication.class);

        // assert
        assertThat(spring.modules()).containsExactly("catalog | Catalog | " + boot + "catalog | false | -",
                "extra | Extra | io.quarkiverse.modulith.core.parextra.extra | false | -",
                "kernel | Kernel | " + boot + "kernel | false | -",
                "payments | Payments | " + boot + "payment | false | -");
        assertThat(spring.namedInterfaces()).contains(
                "catalog :: api -> [" + boot + "catalog.api.ApiPackage, " + boot + "catalog.api.Product]");
        assertThat(spring.violations()).containsExactly(
                "Module 'payments' depends on module 'extra' via " + boot
                        + "payment.Payment -> io.quarkiverse.modulith.core.parextra.extra.Extra. Allowed targets:"
                        + " catalog :: api, kernel.",
                "Module 'payments' depends on non-exposed type " + boot
                        + "catalog.internal.Stock within module 'catalog'!");
        assertThat(quarkus).isEqualTo(spring);
    }

    @Test
    void usesFullyQualifiedModuleNamesWhenSpringsModulithAsksForThem() {
        // arrange
        String one = BootFqnApplication.class.getPackageName() + ".one";

        // act
        ModelSnapshot spring = SpringSnapshots.of(BootFqnApplication.class);
        ModelSnapshot quarkus = QuarkusSnapshots.of(BootFqnApplication.class);

        // assert
        assertThat(spring.modules()).containsExactly(one + " | One | " + one + " | false | -");
        assertThat(quarkus.modules()).isEqualTo(spring.modules());
    }

    @Test
    void countsThrowsClausesTypeBoundsAndCatchesButNotCastsArraysTypeUsesOrLocals() {
        // arrange
        System.setProperty("quarkus.modulith.verification.allow-field-injection", "false");
        String shapes = "io.quarkiverse.modulith.core.par.shapes.";

        // act
        ModelSnapshot spring = SpringSnapshots.of(ShapesApplication.class);
        ModelSnapshot quarkus = QuarkusSnapshots.of(ShapesApplication.class);

        // assert
        assertThat(spring.dependencies()).containsExactly(
                "bound: " + shapes + "bound.Bounded -> " + shapes + "target.internal.Thing (DEFAULT)",
                "caught: " + shapes + "caught.Catcher -> " + shapes + "target.internal.Problem (DEFAULT)",
                "throwing: " + shapes + "throwing.Thrower -> " + shapes + "target.internal.Problem (DEFAULT)");
        assertThat(quarkus.dependencies()).isEqualTo(spring.dependencies());
    }

    @Test
    void expandsWildcardsIntoOneAllowedDependencyPerInterfaceLikeSpringModulith() {
        // arrange
        String wildcards = WildcardsApplication.class.getPackageName() + ".";

        // act
        ModelSnapshot spring = SpringSnapshots.of(WildcardsApplication.class);
        ModelSnapshot quarkus = QuarkusSnapshots.of(WildcardsApplication.class);

        // assert
        assertThat(spring.details()).contains(
                "bare allowed kernel",
                "bareall allowed plain, kernel",
                "everything allowed store, store :: api, store :: spi, kernel",
                "kernel allowed none",
                "mixed allowed store :: api, store, store :: spi, plain, kernel",
                "named allowed store :: api, store :: spi, kernel");
        assertThat(spring.violations()).containsExactly(
                "Module 'bare' depends on module 'plain' via " + wildcards + "bare.Bare -> " + wildcards
                        + "plain.Plain. Allowed targets: kernel.",
                "Module 'bare' depends on module 'plain' via " + wildcards + "bare.Bare -> " + wildcards
                        + "plain.internal.PlainSecret. Allowed targets: kernel.",
                "Module 'bareall' depends on non-exposed type " + wildcards
                        + "plain.internal.PlainSecret within module 'plain'!",
                "Module 'everything' depends on module 'plain' via " + wildcards + "everything.Everything -> "
                        + wildcards + "plain.Plain. Allowed targets: store, store :: api, store :: spi, kernel.",
                "Module 'everything' depends on non-exposed type " + wildcards
                        + "store.internal.Secret within module 'store'!",
                "Module 'mixed' depends on module 'named' via " + wildcards + "mixed.Mixed -> " + wildcards
                        + "named.Named. Allowed targets: store :: api, store, store :: spi, plain, kernel.",
                "Module 'named' depends on module 'store' via " + wildcards + "named.Named -> " + wildcards
                        + "store.Store. Allowed targets: store :: api, store :: spi, kernel.",
                "Module 'named' depends on non-exposed type " + wildcards
                        + "store.internal.Secret within module 'store'!");
        assertThat(quarkus).isEqualTo(spring);
    }

    @ParameterizedTest
    @MethodSource("fixtures")
    void exportsTheAllowedDependenciesSpringModulithExports(Class<?> application, String springStrategy,
            String quarkusStrategy) {
        // arrange
        System.setProperty("spring.modulith.detection-strategy", springStrategy);
        System.setProperty("quarkus.modulith.detection-strategy", quarkusStrategy);

        // act
        String spring = SpringSnapshots.fullJson(application);
        String quarkus = new ApplicationModulesExporter(ApplicationModules.of(application, ClassLocations.ALL))
                .toFullJson();

        // assert
        assertThat(allowedDependencies(spring)).isNotEmpty();
        assertThat(allowedDependencies(quarkus)).isEqualTo(allowedDependencies(spring));
    }

    @Test
    void arrangesNamedInterfacesInADetectionStrategyLikeSpringModulith() {
        // arrange
        System.setProperty("spring.modulith.detection-strategy", SpringArrangingStrategy.class.getName());
        System.setProperty("quarkus.modulith.detection-strategy", QuarkusArrangingStrategy.class.getName());
        String arranged = ArrangedApplication.class.getPackageName() + ".";

        // act
        ModelSnapshot spring = SpringSnapshots.of(ArrangedApplication.class);
        ModelSnapshot quarkus = QuarkusSnapshots.of(ArrangedApplication.class);

        // assert
        assertThat(spring.namedInterfaces()).containsExactly(
                "catalog :: <<UNNAMED>> -> [" + arranged + "catalog.Catalog]",
                "catalog :: api -> [" + arranged + "catalog.web.CatalogApi]",
                "client :: <<UNNAMED>> -> [" + arranged + "client.Client]",
                "client :: api -> []",
                "reader :: <<UNNAMED>> -> [" + arranged + "reader.Reader]",
                "reader :: api -> []");
        assertThat(spring.violations()).containsExactly(
                "Module 'client' depends on module 'catalog' via " + arranged + "client.Client -> " + arranged
                        + "catalog.Catalog. Allowed targets: catalog :: api.",
                "Module 'client' depends on non-exposed type " + arranged
                        + "catalog.web.WebSupport within module 'catalog'!",
                "Module 'reader' depends on non-exposed type " + arranged
                        + "catalog.web.WebSupport within module 'catalog'!");
        assertThat(quarkus).isEqualTo(spring);
    }

    @Test
    void detectsPackagesAnnotatedWithTheJMoleculesModuleLikeSpringModulith() {
        // arrange
        System.setProperty("spring.modulith.detection-strategy", "explicitly-annotated");
        System.setProperty("quarkus.modulith.detection-strategy", "explicitly-annotated");
        String annotated = AnnotatedApplication.class.getPackageName() + ".";

        // act
        ModelSnapshot spring = SpringSnapshots.of(AnnotatedApplication.class);
        ModelSnapshot quarkus = QuarkusSnapshots.of(AnnotatedApplication.class);

        // assert
        assertThat(spring.modules()).containsExactly(
                "first | First | " + annotated + "first | false | -",
                "second | Second | " + annotated + "group.second | false | -",
                "third | Third one | " + annotated + "third | false | -");
        assertThat(spring.dependencies()).contains(
                "third: " + annotated + "third.Third -> " + annotated + "first.First (DEFAULT)");
        assertThat(quarkus).isEqualTo(spring);
    }

    @Test
    void findsTheDomainEventAnnotationInTheTypeHierarchyLikeSpringModulith() {
        // arrange
        String sales = JmoleculesApplication.class.getPackageName() + ".sales.";

        // act
        ModelSnapshot spring = SpringSnapshots.of(JmoleculesApplication.class);
        ModelSnapshot quarkus = QuarkusSnapshots.of(JmoleculesApplication.class);

        // assert
        assertThat(spring.details()).contains(
                "sales event " + sales + "Auditable",
                "sales event " + sales + "Notifiable",
                "sales event " + sales + "Marked",
                "sales event " + sales + "OrderPaid",
                "sales event " + sales + "OrderRefunded",
                "sales event " + sales + "OrderCancelled",
                "sales event " + sales + "OrderArchived",
                "sales source " + sales + "OrderPaid <- i.q.m.c.p.j.s.Order.pay()",
                "sales source " + sales + "OrderCancelled <- i.q.m.c.p.j.s.Order.cancel()");
        assertThat(quarkus.details()).isEqualTo(spring.details());
    }

    /**
     * @return the {@code allowedDependencies} array of each module of an exported model, {@code -} for a module that
     *         exports none, without white space
     */
    private static List<String> allowedDependencies(String json) {
        return Stream.of(json.replaceAll("\\s", "").split("(?=\"[^\"]+\":\\{\"displayName\":)")).skip(1)
                .map(it -> it.substring(0, it.indexOf(':')) + "=" + ALLOWED_DEPENDENCIES.matcher(it).results()
                        .map(MatchResult::group).findFirst().orElse("-"))
                .toList();
    }
}
