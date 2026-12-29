package io.quarkiverse.modulith.deployment.moduletest;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.deployment.fixtures.valid.ShopApplication;
import io.quarkiverse.modulith.deployment.fixtures.valid.catalog.internal.CatalogProductLookup;
import io.quarkus.arc.Arc;
import io.quarkus.test.QuarkusExtensionTest;

public class RestrictedEntityPackagesTest {

    private static final String BASE = "io.quarkiverse.modulith.deployment.fixtures.valid";

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addPackages(true, ShopApplication.class.getPackage()))
            .overrideConfigKey("quarkus.modulith.test.module", "catalog")
            .overrideConfigKey("quarkus.modulith.test.restrict-entities", "true")
            .overrideConfigKey("quarkus.hibernate-orm.packages", BASE + ".shared," + BASE + ".catalog")
            .overrideConfigKey("quarkus.arc.remove-unused-beans", "false")
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false");

    @Test
    void buildsWhenTheEntityPackagesCoverTheStartedModules() {
        // act
        boolean catalog = Arc.container().instance(CatalogProductLookup.class).isAvailable();

        // assert
        assertThat(catalog).isTrue();
    }
}
