package io.quarkiverse.modulith.it.moduletests.shipping;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import jakarta.inject.Inject;
import jakarta.persistence.EntityManagerFactory;

import org.junit.jupiter.api.Test;

import io.quarkiverse.modulith.it.moduletests.MappedEntities;
import io.quarkiverse.modulith.test.ApplicationModuleTest;
import io.quarkiverse.modulith.test.ApplicationModuleTestProfile;
import io.quarkiverse.modulith.test.BootstrapMode;
import io.quarkus.test.junit.TestProfile;

/**
 * Starts shipping and all its dependencies, so the entities of shipping and inventory are mapped and the one of the
 * audit module is not.
 */
@ApplicationModuleTest(mode = BootstrapMode.ALL_DEPENDENCIES, restrictEntities = true)
@TestProfile(ShippingEntitiesTest.Profile.class)
class ShippingEntitiesTest {

    public static class Profile extends ApplicationModuleTestProfile {
    }

    @Inject
    EntityManagerFactory factory;

    @Test
    void mapsTheEntitiesOfTheModuleAndOfItsDependencies() {
        // act
        List<String> entities = MappedEntities.entities(factory);

        // assert
        assertThat(entities).containsExactly("ShippedParcel", "StockItem");
        assertThat(MappedEntities.managedTypes(factory)).containsExactly("BaseEntity", "ShippedParcel", "StockItem");
    }
}
