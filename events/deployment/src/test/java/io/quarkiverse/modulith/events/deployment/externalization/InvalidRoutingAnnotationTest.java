package io.quarkiverse.modulith.events.deployment.externalization;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.events.deployment.externalization.fixtures.routed.Invoiced;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.routed.Invoices;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.routed.Refunded;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.routed.Topic;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.support.RecordingTransport;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.support.SentMessage;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * An expression of a listed routing annotation that cannot be compiled fails the build like one of
 * {@code @Externalized}.
 */
class InvalidRoutingAnnotationTest {

    @RegisterExtension
    static final QuarkusExtensionTest test = new QuarkusExtensionTest()
            .withApplicationRoot(archive -> archive.addClasses(Refunded.class, Invoices.class, Topic.class,
                    Invoiced.class,
                    RecordingTransport.class, SentMessage.class))
            .overrideConfigKey("quarkus.modulith.base-package", Invoices.PACKAGE)
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false")
            .overrideConfigKey("quarkus.modulith.events.externalization.routing-annotations", Topic.class.getName())
            .assertException(failure -> assertThat(failure).isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("The routing annotation on " + Refunded.class.getName()
                            + ": Invalid routing expression '{event.missing}'"));

    @Test
    void failsTheBuild() {
    }
}
