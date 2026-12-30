package io.quarkiverse.modulith.events.deployment.externalization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.Map;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.events.RoutingTarget;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.routed.Invoiced;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.routed.Invoices;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.routed.Topic;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.support.RecordingTransport;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.support.SentMessage;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * Expressions of an annotation of the application, selected with {@code selectAndRoute}, are compiled once the
 * annotation is listed in {@code quarkus.modulith.events.externalization.routing-annotations}.
 */
class RoutingAnnotationsTest {

    @RegisterExtension
    static final QuarkusExtensionTest test = new QuarkusExtensionTest()
            .withApplicationRoot(archive -> archive.addClasses(Invoiced.class, Invoices.class, Topic.class,
                    RecordingTransport.class, SentMessage.class))
            .overrideConfigKey("quarkus.modulith.base-package", Invoices.PACKAGE)
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false")
            .overrideConfigKey("quarkus.modulith.events.externalization.routing-annotations", Topic.class.getName());

    @Inject
    Invoices invoices;

    @Inject
    RecordingTransport transport;

    @Test
    void evaluatesTheExpressionsOfAListedRoutingAnnotation() {
        // act
        invoices.invoice(new Invoiced("i-1", "acme"));

        // assert
        await().atMost(Duration.ofSeconds(5)).until(() -> transport.sent().size() == 1);
        assertThat(transport.sent()).containsExactly(new SentMessage(new Invoiced("i-1", "acme"),
                RoutingTarget.parse("acme-invoices::i-1"), Map.of()));
    }
}
