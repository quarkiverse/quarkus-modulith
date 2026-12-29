package io.quarkiverse.modulith.deployment.model;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.core.ApplicationModuleIdentifier;
import io.quarkiverse.modulith.core.ApplicationModuleIdentifiers;
import io.quarkiverse.modulith.deployment.fixtures.valid.ShopApplication;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * The {@code ApplicationModuleIdentifiers} bean of the extension is a default bean: the one an application produces
 * replaces it instead of making the injection point ambiguous.
 */
public class ModuleIdentifiersOverrideTest {

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addPackages(true, ShopApplication.class.getPackage())
                    .addClass(OwnModuleIdentifiers.class))
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false");

    @Inject
    ApplicationModuleIdentifiers identifiers;

    @Test
    void injectsTheIdentifiersTheApplicationProduces() {
        // act
        var values = identifiers.stream().map(ApplicationModuleIdentifier::toString).toList();

        // assert
        assertThat(values).containsExactly("own");
    }
}
