package io.quarkiverse.modulith.deployment.moduletest;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.deployment.fixtures.valid.ShopApplication;
import io.quarkiverse.modulith.deployment.fixtures.valid.catalog.internal.CatalogProductLookup;
import io.quarkiverse.modulith.deployment.fixtures.valid.order.OrderManagement;
import io.quarkiverse.modulith.deployment.fixtures.valid.shipping.ShippingService;
import io.quarkus.arc.Arc;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * The shipping module injects a bean of catalog and only refers to an event type of order.
 */
public class ComponentsBootstrapDependenciesTest {

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addPackages(true, ShopApplication.class.getPackage())
                    .addClass(SetupResource.class))
            .overrideConfigKey("quarkus.modulith.test.module", "shipping")
            .overrideConfigKey("quarkus.modulith.test.bootstrap-mode", "all-dependencies")
            .overrideConfigKey("quarkus.modulith.test.bootstrap-dependencies", "components")
            .overrideConfigKey("quarkus.arc.remove-unused-beans", "false")
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false");

    @Test
    void startsOnlyTheModulesWhoseBeansTheModuleInjects() {
        // act
        boolean order = Arc.container().instance(OrderManagement.class).isAvailable();

        // assert
        assertThat(order).isFalse();
        assertThat(Arc.container().instance(ShippingService.class).isAvailable()).isTrue();
        assertThat(Arc.container().instance(CatalogProductLookup.class).isAvailable()).isTrue();
        assertThat(SetupResource.read()).isEqualTo("module=shipping\nbootstrap-mode=ALL_DEPENDENCIES\n"
                + "dependencies=catalog\nextra-includes=\nshared-modules=shared\n");
    }
}
