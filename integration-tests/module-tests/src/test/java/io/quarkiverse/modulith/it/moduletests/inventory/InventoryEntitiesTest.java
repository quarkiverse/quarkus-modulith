package io.quarkiverse.modulith.it.moduletests.inventory;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.junit.jupiter.api.Test;

import io.quarkiverse.modulith.core.JavaPackage;
import io.quarkiverse.modulith.it.moduletests.MappedEntities;
import io.quarkiverse.modulith.test.ApplicationModuleTest;
import io.quarkiverse.modulith.test.ApplicationModuleTestProfile;
import io.quarkiverse.modulith.test.ModuleTestExecution;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.TestProfile;

/**
 * A standalone module test that only maps the entities of the started modules: inventory and the shared module.
 */
@ApplicationModuleTest(restrictEntities = true)
@TestProfile(InventoryEntitiesTest.Profile.class)
class InventoryEntitiesTest {

    public static class Profile extends ApplicationModuleTestProfile {
    }

    @Inject
    EntityManagerFactory factory;

    @Inject
    EntityManager entityManager;

    @ConfigProperty(name = "quarkus.hibernate-orm.packages")
    List<String> packages;

    @Test
    void mapsOnlyTheEntitiesOfTheStartedModules() {
        // act
        List<String> entities = MappedEntities.entities(factory);

        // assert
        assertThat(entities).containsExactly("StockItem");
        assertThat(MappedEntities.managedTypes(factory)).containsExactly("BaseEntity", "StockItem");
    }

    @Test
    void theEntityPackagesAreTheBasePackagesOfTheStartedModules(ModuleTestExecution execution) {
        // act
        List<String> started = execution.getBootstrapPackages().stream().map(JavaPackage::getName).toList();

        // assert
        assertThat(packages).containsExactlyElementsOf(started).containsExactly(
                "io.quarkiverse.modulith.it.moduletests.inventory", "io.quarkiverse.modulith.it.moduletests.shared");
    }

    @Test
    void persistsTheEntitiesOfTheModuleUnderTest() {
        // arrange
        StockItem item = new StockItem("sku-entity");

        // act
        QuarkusTransaction.requiringNew().run(() -> entityManager.persist(item));

        // assert
        assertThat(entityManager.find(StockItem.class, item.getId())).extracting(StockItem::getSku)
                .isEqualTo("sku-entity");
    }
}
