package io.quarkiverse.modulith.events.deployment;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.events.core.EventTypes;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.custom.CustomConfiguration;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.routing.audit.AuditLog;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.shop.order.OrderNoted;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.shop.order.OrderPlaced;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.support.RecordingTransport;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.support.SentMessage;
import io.quarkiverse.modulith.events.runtime.ListenedEventTypes;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * An externalization configuration of the application can select any event externalization observes, so the stored event types
 * are as wide as the observed ones: every class when a bean injects {@code Event<Object>}.
 */
public class CustomExternalizationEventTypesTest {

    static final UUID PUBLICATION = new UUID(0, 42);

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addPackages(true, OrderPlaced.class.getPackage().getName())
                    .addClasses(RecordingTransport.class, SentMessage.class, AuditLog.class, CustomConfiguration.class))
            .overrideConfigKey("quarkus.modulith.base-package",
                    "io.quarkiverse.modulith.events.deployment.externalization.fixtures.shop")
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false");

    @Inject
    ListenedEventTypes listened;

    @Test
    void acceptsEveryTypeExternalizationObserves() {
        // act
        Class<?> unannotated = EventTypes.load(PUBLICATION, OrderNoted.class.getName());

        // assert
        assertThat(unannotated).isEqualTo(OrderNoted.class);
        assertThat(listened.names()).contains("java.lang.Object");
    }
}
