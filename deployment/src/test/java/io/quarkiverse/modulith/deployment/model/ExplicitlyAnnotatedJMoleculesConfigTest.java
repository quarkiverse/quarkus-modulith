package io.quarkiverse.modulith.deployment.model;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.core.ApplicationModule;
import io.quarkiverse.modulith.core.ApplicationModules;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * With {@code explicitly-annotated}, a package annotated with jMolecules' {@code @Module} is a module just like one
 * annotated with {@code @ApplicationModule}.
 */
public class ExplicitlyAnnotatedJMoleculesConfigTest {

    static final String JMODULE = "io.quarkiverse.modulith.deployment.fixtures.model.jmodule";

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addPackages(true, JMODULE))
            .overrideConfigKey("quarkus.modulith.base-package", JMODULE)
            .overrideConfigKey("quarkus.modulith.detection-strategy", "explicitly-annotated")
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false");

    @Inject
    ApplicationModules modules;

    @Test
    void detectsThePackagesAnnotatedWithTheJMoleculesModule() {
        // act
        var names = modules.stream().map(ApplicationModule::getName).toList();

        // assert
        assertThat(names).containsExactly("stock", "selling");
        assertThat(modules.getModuleByName("selling")).hasValueSatisfying(it -> {
            assertThat(it.getDisplayName()).isEqualTo("Sales Department");
            assertThat(it.getBasePackage()).isEqualTo(JMODULE + ".sales");
            assertThat(it.getAllowedDependencies()).isEmpty();
            assertThat(it.getDependencies()).containsExactly("stock");
        });
        assertThat(modules.getModuleForType(JMODULE + ".plain.Plain")).isEmpty();
    }
}
