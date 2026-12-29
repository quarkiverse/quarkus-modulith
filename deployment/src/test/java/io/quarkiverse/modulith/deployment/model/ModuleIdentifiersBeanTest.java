package io.quarkiverse.modulith.deployment.model;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.core.ApplicationModuleIdentifier;
import io.quarkiverse.modulith.core.ApplicationModuleIdentifiers;
import io.quarkiverse.modulith.core.ApplicationModules;
import io.quarkiverse.modulith.deployment.fixtures.valid.ShopApplication;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * The {@code ApplicationModuleIdentifiers} bean, like the one of Spring Modulith's runtime auto-configuration. No test
 * of this class reads the module model, which is what the last assertions rely on.
 */
public class ModuleIdentifiersBeanTest {

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addPackages(true, ShopApplication.class.getPackage())
                    .addClass(CreatedBeans.class))
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false");

    @Inject
    ApplicationModuleIdentifiers identifiers;

    @Test
    void listsTheModulesInDependencyOrderWithoutReadingTheModel() {
        // act
        var values = identifiers.stream().map(ApplicationModuleIdentifier::toString).toList();

        // assert
        assertThat(values).containsExactly("order", "shared", "catalog", "inventory", "shipping");
        assertThat(identifiers).containsExactlyElementsOf(identifiers.stream().toList());
        assertThat(CreatedBeans.isCreated(ApplicationModules.class)).isFalse();
    }
}
