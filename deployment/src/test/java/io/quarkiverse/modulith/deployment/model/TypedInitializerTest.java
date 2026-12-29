package io.quarkiverse.modulith.deployment.model;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.enterprise.inject.Any;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.modulith.ApplicationModuleInitializer;

import io.quarkiverse.modulith.deployment.fixtures.model.typedinit.order.TypedOrderInitializer;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * An initializer whose {@code @Typed} names only the deprecated Quarkus Modulith interface still runs.
 */
public class TypedInitializerTest {

    static final String INIT = "io.quarkiverse.modulith.deployment.fixtures.model.typedinit";

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addPackages(true, INIT))
            .overrideConfigKey("quarkus.modulith.base-package", INIT)
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false");

    @Inject
    @Any
    Instance<ApplicationModuleInitializer> springInitializers;

    @Test
    void runsAnInitializerTypedOnlyByTheDeprecatedInterfaceOnce() {
        // assert
        assertThat(springInitializers.isUnsatisfied()).isTrue();
        assertThat(TypedOrderInitializer.CALLS).containsExactly("typed order");
    }
}
