package io.quarkiverse.modulith.deployment.model;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.inject.Inject;

import org.jboss.shrinkwrap.api.asset.StringAsset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.core.ApplicationModuleIdentifier;
import io.quarkiverse.modulith.core.ApplicationModuleIdentifiers;
import io.quarkiverse.modulith.core.ApplicationModules;
import io.quarkiverse.modulith.core.ApplicationModulesFactory;
import io.quarkiverse.modulith.deployment.fixtures.valid.ShopApplication;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * Every build uses the {@link ApplicationModulesFactory} the class path registers, not only the build of a module
 * test: Spring Modulith's runtime bootstrap gives the application class to the registered factory as well. The
 * application's {@code @Modulith} type is the valid fixture, and only the factory's model has the nested fixture's
 * modules. The base package configured for the build's own analysis does not apply to the factory's model.
 */
public class RegisteredFactoryModelTest {

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addPackages(true, ShopApplication.class.getPackage())
                    .addPackages(true, NestedFixtureFactory.NESTED)
                    .addClass(NestedFixtureFactory.class)
                    .addAsResource(new StringAsset(NestedFixtureFactory.class.getName()),
                            "META-INF/services/" + ApplicationModulesFactory.class.getName()))
            .overrideConfigKey("quarkus.modulith.base-package", ShopApplication.class.getPackageName())
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false");

    @Inject
    ApplicationModules modules;

    @Inject
    ApplicationModuleIdentifiers identifiers;

    @Test
    void buildsTheModelWithTheRegisteredFactory() {
        // act
        String basePackage = modules.getBasePackage();

        // assert
        assertThat(basePackage).isEqualTo(NestedFixtureFactory.NESTED);
        assertThat(identifiers.stream().map(ApplicationModuleIdentifier::toString)).contains("billing", "order")
                .doesNotContain("inventory", "shipping");
    }
}
