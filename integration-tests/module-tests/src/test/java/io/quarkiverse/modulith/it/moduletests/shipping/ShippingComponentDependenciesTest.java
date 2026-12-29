package io.quarkiverse.modulith.it.moduletests.shipping;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.Map;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import io.quarkiverse.modulith.it.moduletests.audit.AuditLog;
import io.quarkiverse.modulith.it.moduletests.catalog.Catalog;
import io.quarkiverse.modulith.it.moduletests.inventory.Inventory;
import io.quarkiverse.modulith.it.moduletests.order.OrderPlaced;
import io.quarkiverse.modulith.it.moduletests.order.Orders;
import io.quarkiverse.modulith.test.ApplicationModuleTest;
import io.quarkiverse.modulith.test.ApplicationModuleTestProfile;
import io.quarkiverse.modulith.test.BootstrapMode;
import io.quarkiverse.modulith.test.ModuleTestExecution;
import io.quarkiverse.modulith.test.Scenario;
import io.quarkus.arc.Arc;
import io.quarkus.test.junit.TestProfile;

/**
 * With {@code quarkus.modulith.test.bootstrap-dependencies=components} only the modules whose beans are injected
 * start: inventory, which shipping injects, but not order, whose event inventory only listens to.
 */
@ApplicationModuleTest(mode = BootstrapMode.ALL_DEPENDENCIES, extraIncludes = "audit")
@TestProfile(ShippingComponentDependenciesTest.Profile.class)
class ShippingComponentDependenciesTest {

    public static class Profile extends ApplicationModuleTestProfile {

        @Override
        protected Map<String, String> additionalConfigOverrides() {
            return Map.of("quarkus.modulith.test.bootstrap-dependencies", "components");
        }
    }

    @ParameterizedTest
    @ValueSource(classes = { Shipping.class, Inventory.class, AuditLog.class })
    void startsTheModulesWhoseBeansAreInjectedAndTheExtraModule(Class<?> type) {
        // act
        boolean available = Arc.container().instance(type).isAvailable();

        // assert
        assertThat(available).isTrue();
    }

    @ParameterizedTest
    @ValueSource(classes = { Orders.class, Catalog.class })
    void leavesOutTheModuleWhoseEventsAreOnlyListenedTo(Class<?> type) {
        // act
        boolean available = Arc.container().instance(type).isAvailable();

        // assert
        assertThat(available).isFalse();
    }

    @Test
    void describesTheExecution(ModuleTestExecution execution) {
        // act
        String description = execution.toString();

        // assert
        assertThat(description).isEqualTo("ModuleTestExecution[module=shipping, mode=ALL_DEPENDENCIES, "
                + "started=[shipping, inventory, audit, shared]]");
    }

    /**
     * Nested test classes run in the module test of the enclosing class, with its profile.
     */
    @Nested
    class WhenAnOrderIsPlacedElsewhere {

        @Test
        void listensToTheEventsOfTheModuleThatIsNotStarted(Scenario scenario) {
            // arrange
            Inventory inventory = Arc.container().instance(Inventory.class).get();
            int before = inventory.stockOf("sku-components");

            // act
            scenario.publish(new OrderPlaced("o-c1", "sku-components", 4))
                    .andWaitAtMost(Duration.ofSeconds(5))
                    .andWaitForStateChange(() -> inventory.stockOf("sku-components"), stock -> stock == before - 4)
                    .andExpect(OrderPlaced.class)
                    .toArrive();

            // assert
            assertThat(inventory.stockOf("sku-components")).isEqualTo(before - 4);
        }
    }
}
