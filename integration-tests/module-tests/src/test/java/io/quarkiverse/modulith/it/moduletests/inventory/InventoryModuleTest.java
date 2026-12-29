package io.quarkiverse.modulith.it.moduletests.inventory;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import jakarta.inject.Inject;
import jakarta.persistence.EntityManagerFactory;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import io.quarkiverse.modulith.core.ApplicationModule;
import io.quarkiverse.modulith.core.ApplicationModuleIdentifier;
import io.quarkiverse.modulith.core.DependencyDepth;
import io.quarkiverse.modulith.it.moduletests.MappedEntities;
import io.quarkiverse.modulith.it.moduletests.audit.AuditLog;
import io.quarkiverse.modulith.it.moduletests.catalog.Catalog;
import io.quarkiverse.modulith.it.moduletests.order.OrderPlaced;
import io.quarkiverse.modulith.it.moduletests.order.Orders;
import io.quarkiverse.modulith.it.moduletests.shared.Sequence;
import io.quarkiverse.modulith.it.moduletests.shipping.Shipping;
import io.quarkiverse.modulith.test.ApplicationModuleTest;
import io.quarkiverse.modulith.test.ApplicationModuleTestProfile;
import io.quarkiverse.modulith.test.BootstrapMode;
import io.quarkiverse.modulith.test.ModuleTestExecution;
import io.quarkiverse.modulith.test.Scenario;
import io.quarkus.arc.Arc;
import io.quarkus.test.junit.TestProfile;

@ApplicationModuleTest
@TestProfile(InventoryModuleTest.Profile.class)
class InventoryModuleTest {

    public static class Profile extends ApplicationModuleTestProfile {
    }

    @Inject
    Inventory inventory;

    @Inject
    EntityManagerFactory factory;

    @ParameterizedTest
    @ValueSource(classes = { Inventory.class, Sequence.class })
    void startsTheModuleAndTheSharedModule(Class<?> type) {
        // act
        boolean available = Arc.container().instance(type).isAvailable();

        // assert
        assertThat(available).isTrue();
    }

    @ParameterizedTest
    @ValueSource(classes = { Orders.class, Catalog.class, Shipping.class, AuditLog.class })
    void leavesOutTheOtherModules(Class<?> type) {
        // act
        boolean available = Arc.container().instance(type).isAvailable();

        // assert
        assertThat(available).isFalse();
    }

    @Test
    void reservesStockWhenAnOrderIsPlaced(Scenario scenario) {
        // arrange
        int before = inventory.stockOf("sku-standalone");

        // act
        int after = scenario.publish(new OrderPlaced("o-1", "sku-standalone", 5))
                .andWaitAtMost(Duration.ofSeconds(5))
                .andWaitForStateChange(() -> inventory.stockOf("sku-standalone"), stock -> stock == before - 5)
                .andExpect(OrderPlaced.class)
                .toArrive()
                .quantity();

        // assert
        assertThat(after).isEqualTo(5);
    }

    @Test
    void describesTheExecution(ModuleTestExecution execution) {
        // act
        String module = execution.getModule().getName();

        // assert
        assertThat(module).isEqualTo("inventory");
        assertThat(execution.getBootstrapMode()).isEqualTo(BootstrapMode.STANDALONE);
        assertThat(execution.getDependencies()).isEmpty();
        assertThat(execution.getSharedModules()).extracting(ApplicationModule::getName).containsExactly("shared");
        assertThat(execution).extracting(ApplicationModule::getName).containsExactly("inventory", "shared");
    }

    @Test
    void keepsTheEntitiesOfAllModulesMappedByDefault() {
        // act
        boolean audit = Arc.container().instance(AuditLog.class).isAvailable();

        // assert
        assertThat(audit).isFalse();
        assertThat(MappedEntities.entities(factory)).containsExactly("AuditEntry", "ShippedParcel", "StockItem");
    }

    @Test
    void verifiesTheModuleUnderTest(ModuleTestExecution execution) {
        // act
        boolean shared = execution.isIncludedInExecution(ApplicationModuleIdentifier.of("shared"));

        // assert
        assertThat(shared).isTrue();
        assertThat(execution.isIncludedInExecution(ApplicationModuleIdentifier.of("order"))).isFalse();
        assertThat(execution.getBootstrapMode().getDepth()).isEqualTo(DependencyDepth.NONE);
        execution.verifyModule();
    }

    /**
     * Nested test classes run in the module test of the enclosing class.
     */
    @Nested
    class WhenAnOrderIsPlaced {

        @Test
        void runsInTheModuleTestOfTheEnclosingClass(ModuleTestExecution execution) {
            // act
            String module = execution.getModule().getName();

            // assert
            assertThat(module).isEqualTo("inventory");
            assertThat(execution.getBootstrapMode()).isEqualTo(BootstrapMode.STANDALONE);
            assertThat(Arc.container().instance(Orders.class).isAvailable()).isFalse();
        }

        @Nested
        class Twice {

            @Test
            void reservesStockForBothOrders(Scenario scenario, ModuleTestExecution execution) {
                // arrange
                int before = inventory.stockOf("sku-nested");

                // act
                scenario.stimulate((tx, events) -> {
                    tx.executeWithoutResult(() -> events.fire(new OrderPlaced("o-n1", "sku-nested", 2)));
                    tx.executeWithoutResult(() -> events.fire(new OrderPlaced("o-n2", "sku-nested", 3)));
                })
                        .andWaitAtMost(Duration.ofSeconds(5))
                        .andWaitForStateChange(() -> inventory.stockOf("sku-nested"), stock -> stock == before - 5)
                        .andVerifyEvents(events -> assertThat(events.ofType(OrderPlaced.class)).hasSize(2));

                // assert
                assertThat(execution).extracting(ApplicationModule::getName).containsExactly("inventory", "shared");
            }
        }
    }
}
