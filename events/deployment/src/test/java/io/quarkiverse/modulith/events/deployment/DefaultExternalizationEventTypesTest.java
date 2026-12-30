package io.quarkiverse.modulith.events.deployment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.events.core.EventTypes;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.routing.audit.AuditLog;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.shop.order.OrderNoted;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.shop.order.OrderPlaced;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.support.RecordingTransport;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.support.SentMessage;
import io.quarkiverse.modulith.events.runtime.ListenedEventTypes;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * The default externalization configuration only selects the annotated types, so a bean that injects {@code Event<Object>} does
 * not widen the stored event types to every class.
 */
public class DefaultExternalizationEventTypesTest {

    static final UUID PUBLICATION = new UUID(0, 42);

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addPackages(true, OrderPlaced.class.getPackage().getName())
                    .addClasses(RecordingTransport.class, SentMessage.class, AuditLog.class))
            .overrideConfigKey("quarkus.modulith.base-package",
                    "io.quarkiverse.modulith.events.deployment.externalization.fixtures.shop")
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false");

    @Inject
    ListenedEventTypes listened;

    @Test
    void acceptsOnlyTheAnnotatedTypes() {
        // arrange
        String unannotated = OrderNoted.class.getName();

        // act
        Class<?> annotated = EventTypes.load(PUBLICATION, OrderPlaced.class.getName());

        // assert
        assertThat(annotated).isEqualTo(OrderPlaced.class);
        assertThat(listened.names()).contains(OrderPlaced.class.getName()).doesNotContain("java.lang.Object");
        assertThatThrownBy(() -> EventTypes.load(PUBLICATION, unannotated))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Cannot read event publication " + PUBLICATION + " of type " + unannotated
                        + ": no listener of this application takes this type");
    }
}
