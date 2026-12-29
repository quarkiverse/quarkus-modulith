package io.quarkiverse.modulith.observability.deployment;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.observability.ModulithObservationConvention;
import io.quarkiverse.modulith.observability.deployment.app.ObservedApplication;
import io.quarkus.test.QuarkusExtensionTest;

public class ConflictingConventionsTest {

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addPackages(true, ObservedApplication.class.getPackage())
                    .addClasses(TestTelemetry.class, TestConvention.class, OtherConvention.class))
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false")
            .assertException(thrown -> assertThat(thrown)
                    .hasStackTraceContaining("Ambiguous dependencies for type "
                            + ModulithObservationConvention.class.getName())
                    .hasStackTraceContaining(TestConvention.class.getName())
                    .hasStackTraceContaining(OtherConvention.class.getName()));

    @Test
    void failsTheBuild() {
    }
}
