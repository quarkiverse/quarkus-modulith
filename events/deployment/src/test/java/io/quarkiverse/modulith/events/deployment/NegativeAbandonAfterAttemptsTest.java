package io.quarkiverse.modulith.events.deployment;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.events.deployment.memory.Charged;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * An attempt limit of -5 would abandon every publication before its first delivery, so the application does not start.
 */
public class NegativeAbandonAfterAttemptsTest {

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addPackage(Charged.class.getPackage()))
            .overrideConfigKey("quarkus.modulith.base-package", Charged.class.getPackageName())
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false")
            .overrideConfigKey("quarkus.http.test-port", "0")
            .overrideConfigKey("quarkus.modulith.events.resubmission.abandon-after-attempts", "-5")
            .assertException(failure -> assertThat(failure).hasStackTraceContaining(
                    "quarkus.modulith.events.resubmission.abandon-after-attempts must be at least 1, or -1 to never"
                            + " abandon, got -5"));

    @Test
    void failsTheStartup() {
    }
}
