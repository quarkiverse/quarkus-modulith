package io.quarkiverse.modulith.test;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.quarkiverse.modulith.core.ApplicationModule;
import io.quarkiverse.modulith.core.ApplicationModules;
import io.quarkiverse.modulith.core.DependencyDepth;
import io.quarkiverse.modulith.test.started.StartedApplication;
import io.quarkiverse.modulith.testing.BootstrapDependencies;
import io.quarkiverse.modulith.testing.ModuleTestModules;

class ModuleTestModulesTest {

    private static final String BASE = "io.quarkiverse.modulith.test.started.";

    private final ApplicationModules modules = TestApplicationModules.of(StartedApplication.class);

    static Stream<Arguments> dependencies() {
        return Stream.of(
                Arguments.of("shipping", DependencyDepth.NONE, BootstrapDependencies.ALL, List.of()),
                Arguments.of("shipping", DependencyDepth.IMMEDIATE, BootstrapDependencies.ALL, List.of("inventory")),
                Arguments.of("shipping", DependencyDepth.ALL, BootstrapDependencies.ALL,
                        List.of("inventory", "order", "catalog")),
                Arguments.of("inventory", DependencyDepth.IMMEDIATE, BootstrapDependencies.ALL, List.of("order")),
                Arguments.of("shipping", DependencyDepth.NONE, BootstrapDependencies.COMPONENTS, List.of()),
                Arguments.of("shipping", DependencyDepth.IMMEDIATE, BootstrapDependencies.COMPONENTS,
                        List.of("inventory")),
                Arguments.of("shipping", DependencyDepth.ALL, BootstrapDependencies.COMPONENTS, List.of("inventory")),
                Arguments.of("inventory", DependencyDepth.ALL, BootstrapDependencies.COMPONENTS, List.of()),
                Arguments.of("order", DependencyDepth.ALL, BootstrapDependencies.COMPONENTS, List.of("catalog")));
    }

    @ParameterizedTest
    @MethodSource("dependencies")
    void followsTheDependenciesOfTheKindUpToTheDepth(String module, DependencyDepth depth, BootstrapDependencies kind,
            List<String> expected) {
        // act
        List<ApplicationModule> dependencies = ModuleTestModules.dependencies(modules, module(module), depth, kind);

        // assert
        assertThat(dependencies).extracting(ApplicationModule::getName).containsExactlyElementsOf(expected);
    }

    @Test
    void startsTheModuleItsDependenciesTheKnownExtraModulesAndTheSharedModules() {
        // act
        Set<ApplicationModule> started = ModuleTestModules.started(modules, module("inventory"),
                DependencyDepth.IMMEDIATE, BootstrapDependencies.ALL, List.of("audit", "unknown", "order"));

        // assert
        assertThat(started).extracting(ApplicationModule::getName).containsExactly("inventory", "order", "audit",
                "shared");
    }

    @Test
    void listsTheBasePackagesSortedAndOnce() {
        // arrange
        List<ApplicationModule> started = List.of(module("shipping"), module("audit"), module("shipping"));

        // act
        List<String> packages = ModuleTestModules.basePackages(started);

        // assert
        assertThat(packages).containsExactly(BASE + "audit", BASE + "shipping");
    }

    private ApplicationModule module(String name) {
        return modules.getModuleByName(name).orElseThrow();
    }
}
