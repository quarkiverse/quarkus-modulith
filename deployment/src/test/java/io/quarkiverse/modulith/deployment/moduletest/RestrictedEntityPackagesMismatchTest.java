package io.quarkiverse.modulith.deployment.moduletest;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.deployment.fixtures.valid.ShopApplication;
import io.quarkus.test.QuarkusExtensionTest;

public class RestrictedEntityPackagesMismatchTest {

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addPackages(true, ShopApplication.class.getPackage()))
            .overrideConfigKey("quarkus.modulith.test.module", "catalog")
            .overrideConfigKey("quarkus.modulith.test.restrict-entities", "true")
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false")
            .assertException(t -> assertThat(t).hasStackTraceContaining("quarkus.hibernate-orm.packages= does not "
                    + "cover the packages [io.quarkiverse.modulith.deployment.fixtures.valid.catalog, "
                    + "io.quarkiverse.modulith.deployment.fixtures.valid.shared] of the started modules "
                    + "[catalog, shared]."));

    @Test
    void failsTheBuild() {
    }
}
