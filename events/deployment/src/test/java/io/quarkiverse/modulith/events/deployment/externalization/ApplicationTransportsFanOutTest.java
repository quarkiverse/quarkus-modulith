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
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.shop.order.OrderPlaced;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.shop.order.OrderService;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.support.ExternalizedEvents;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * Two transport beans of the application replace the transport of an extension, and every event goes to both.
 */
class ApplicationTransportsFanOutTest {

    @RegisterExtension
    static final QuarkusExtensionTest test = new QuarkusExtensionTest()
            .withApplicationRoot(archive -> archive.addPackages(true, OrderPlaced.class.getPackage().getName())
                    .addClasses(FirstExtensionTransport.class, PlainApplicationTransport.class,
                            OtherApplicationTransport.class, Brokers.class, ExternalizedEvents.class))
            .overrideConfigKey("quarkus.modulith.base-package",
                    "io.quarkiverse.modulith.events.deployment.externalization.fixtures.shop")
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false");

    @Inject
    OrderService orders;

    @Inject
    Brokers brokers;

    @Inject
    ExternalizedEvents externalized;

    @BeforeEach
    void reset() {
        brokers.reset();
        externalized.reset();
    }

    @Test
    void sendsThroughTheTransportsOfTheApplicationOnly() {
        // arrange
        OrderPlaced event = new OrderPlaced("o-1", 1);

        // act
        orders.place(event);

        // assert
        await().atMost(Duration.ofSeconds(5)).until(() -> externalized.received().size() == 2);
        assertThat(brokers.sent()).containsExactlyInAnyOrder("PlainApplicationTransport:" + event,
                "OtherApplicationTransport:" + event);
        assertThat(externalized.brokerResults()).containsExactlyInAnyOrder("OtherApplicationTransport-ack",
                "PlainApplicationTransport-ack");
    }
}
