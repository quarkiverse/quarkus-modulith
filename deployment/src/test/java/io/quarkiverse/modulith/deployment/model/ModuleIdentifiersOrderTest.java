package io.quarkiverse.modulith.deployment.model;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.core.ApplicationModule;
import io.quarkiverse.modulith.core.ApplicationModuleIdentifiers;
import io.quarkiverse.modulith.core.ApplicationModules;
import io.quarkiverse.modulith.core.ApplicationModulesRuntime;
import io.quarkiverse.modulith.deployment.fixtures.valid.ShopApplication;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * The recorded identifiers against the model, and the {@code ApplicationModulesRuntime} bean, which reads the model
 * only when asked for it.
 */
public class ModuleIdentifiersOrderTest {

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addPackages(true, ShopApplication.class.getPackage())
                    .addClass(CreatedBeans.class))
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false");

    @Inject
    ApplicationModuleIdentifiers identifiers;

    @Inject
    ApplicationModulesRuntime runtime;

    @Test
    void readsTheModelWhenAskedAndListsItsModulesInTheSameOrder() {
        // arrange
        boolean createdBefore = CreatedBeans.isCreated(ApplicationModules.class);
        boolean applicationClass = runtime.getRuntime().isApplicationClass(ShopApplication.class);
        boolean createdByTheRuntimeAlone = CreatedBeans.isCreated(ApplicationModules.class);

        // act
        ApplicationModules modules = runtime.get();

        // assert
        assertThat(createdBefore).isFalse();
        assertThat(applicationClass).isTrue();
        assertThat(createdByTheRuntimeAlone).isFalse();
        assertThat(CreatedBeans.isCreated(ApplicationModules.class)).isTrue();
        assertThat(runtime.get()).isSameAs(modules);
        assertThat(identifiers).containsExactlyElementsOf(modules.stream().map(ApplicationModule::getIdentifier).toList());
    }
}
