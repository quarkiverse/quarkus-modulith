package io.quarkiverse.modulith.core.par;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.quarkiverse.modulith.core.ApplicationModule;
import io.quarkiverse.modulith.core.ApplicationModules;
import io.quarkiverse.modulith.core.ClassLocations;
import io.quarkiverse.modulith.core.par.advanced.AdvancedApplication;
import io.quarkiverse.modulith.core.par.annotated.AnnotatedApplication;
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
import io.quarkiverse.modulith.core.par.strategy.QuarkusModulesStrategy;
import io.quarkiverse.modulith.core.par.strategy.SpringModulesStrategy;

/**
 * Builds the model of each fixture with Spring Modulith 2.1.2 and with Quarkus Modulith and compares modules, named
 * interfaces, dependencies with their types, violations, events, aggregate roots, value types and beans.
 */
class SpringModulithParityTest {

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
                Arguments.of(BootFqnApplication.class, "", ""));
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
    void countsThrowsClausesAndTypeBoundsButNotCastsArraysCatchesTypeUsesOrLocals() {
        // arrange
        System.setProperty("quarkus.modulith.verification.allow-field-injection", "false");
        String shapes = "io.quarkiverse.modulith.core.par.shapes.";

        // act
        ModelSnapshot spring = SpringSnapshots.of(ShapesApplication.class);
        ModelSnapshot quarkus = QuarkusSnapshots.of(ShapesApplication.class);

        // assert
        assertThat(spring.dependencies()).containsExactly(
                "bound: " + shapes + "bound.Bounded -> " + shapes + "target.internal.Thing (DEFAULT)",
                "throwing: " + shapes + "throwing.Thrower -> " + shapes + "target.internal.Problem (DEFAULT)");
        assertThat(quarkus.dependencies()).isEqualTo(spring.dependencies());
    }
}
