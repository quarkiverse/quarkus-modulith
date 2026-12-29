package io.quarkiverse.modulith.events.deployment.externalization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.events.RoutingTarget;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.literal.LiteralKeyConfiguration;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.shop.order.OrderCancelled;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.shop.order.OrderPlaced;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.shop.order.OrderService;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.support.RecordingTransport;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.support.SentMessage;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * A key computed from event data with {@code routeKey} is sent as it is, whatever it starts with.
 */
class LiteralRoutingKeyTest {

    @RegisterExtension
    static final QuarkusExtensionTest test = new QuarkusExtensionTest()
            .withApplicationRoot(archive -> archive.addPackages(true, OrderPlaced.class.getPackage().getName())
                    .addClasses(RecordingTransport.class, SentMessage.class, LiteralKeyConfiguration.class))
            .overrideConfigKey("quarkus.modulith.base-package", LiteralKeyConfiguration.SHOP)
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false");

    @Inject
    OrderService orders;

    @Inject
    RecordingTransport transport;

    @Test
    void sendsKeysThatReadLikeExpressionsAsTheyAre() {
        // act
        orders.place(new OrderPlaced("o-1", 1));
        orders.cancel(new OrderCancelled("o-2"));

        // assert
        await().atMost(Duration.ofSeconds(5)).until(() -> transport.sent().size() == 2);
        assertThat(transport.sent()).extracting(SentMessage::target).extracting(RoutingTarget::toString)
                .containsExactlyInAnyOrder("orders::{\"order\":\"o-1\"}", "order.OrderCancelled::#{o-2}");
        assertThat(transport.sent()).extracting(SentMessage::target)
                .allSatisfy(target -> assertThat(target.hasExpression()).isFalse());
    }
}
