package io.quarkiverse.modulith.events.deployment.externalization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.events.deployment.externalization.fixtures.fanout.Brokers;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.fanout.FirstExtensionTransport;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.fanout.OtherApplicationTransport;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.fanout.PlainApplicationTransport;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.fanout.PreferredTransport;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.shop.order.OrderPlaced;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.shop.order.OrderService;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.support.ExternalizedEvents;
import io.quarkiverse.modulith.events.externalization.EventExternalizationTransport;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * An application that selects one transport with {@code @Alternative} and {@code @Priority} keeps exactly that one.
 */
class AlternativeTransportTest {

    @RegisterExtension
    static final QuarkusExtensionTest test = new QuarkusExtensionTest()
            .withApplicationRoot(archive -> archive.addPackages(true, OrderPlaced.class.getPackage().getName())
                    .addClasses(FirstExtensionTransport.class, PlainApplicationTransport.class,
                            OtherApplicationTransport.class, PreferredTransport.class, Brokers.class,
                            ExternalizedEvents.class))
            .overrideConfigKey("quarkus.modulith.base-package",
                    "io.quarkiverse.modulith.events.deployment.externalization.fixtures.shop")
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false");

    @Inject
    OrderService orders;

    @Inject
    Brokers brokers;

    @Inject
    ExternalizedEvents externalized;

    @Inject
    EventExternalizationTransport transport;

    @BeforeEach
    void reset() {
        brokers.reset();
        externalized.reset();
    }

    @Test
    void sendsThroughTheSelectedAlternativeOnly() {
        // arrange
        OrderPlaced event = new OrderPlaced("o-1", 1);

        // act
        orders.place(event);

        // assert
        await().atMost(Duration.ofSeconds(5)).until(() -> externalized.received().size() == 1);
        assertThat(brokers.sent()).containsExactly("preferred:" + event);
        assertThat(transport).isInstanceOf(PreferredTransport.class);
    }
}
