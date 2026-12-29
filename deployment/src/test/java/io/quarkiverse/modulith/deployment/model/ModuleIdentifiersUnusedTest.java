package io.quarkiverse.modulith.deployment.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.core.ApplicationModuleIdentifiers;
import io.quarkiverse.modulith.core.ApplicationModules;
import io.quarkiverse.modulith.core.ApplicationModulesRuntime;
import io.quarkiverse.modulith.deployment.fixtures.valid.ShopApplication;
import io.quarkus.arc.Arc;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * An application that injects neither the module identifiers nor the model: the unused identifiers are removed, and
 * the model is not read at startup although its beans stay for programmatic lookups.
 */
public class ModuleIdentifiersUnusedTest {

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addPackages(true, ShopApplication.class.getPackage())
                    .addClass(CreatedBeans.class))
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false");

    @Test
    void removesTheUnusedIdentifiersAndLeavesTheModelUnread() {
        // act
        boolean identifiers = Arc.container().instance(ApplicationModuleIdentifiers.class).isAvailable();
        boolean runtime = Arc.container().instance(ApplicationModulesRuntime.class).isAvailable();

        // assert
        assertThat(identifiers).isFalse();
        assertThat(runtime).isTrue();
        assertThat(CreatedBeans.isCreated(ApplicationModules.class)).isFalse();
    }
}
