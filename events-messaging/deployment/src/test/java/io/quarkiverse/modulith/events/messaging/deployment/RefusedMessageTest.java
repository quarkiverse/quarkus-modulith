package io.quarkiverse.modulith.events.messaging.deployment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.stream.Stream;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.events.RoutingTarget;
import io.quarkiverse.modulith.events.externalization.EventExternalizationTransport;
import io.quarkiverse.modulith.events.messaging.deployment.fixtures.shop.order.OrderPlaced;
import io.quarkiverse.modulith.events.messaging.deployment.fixtures.support.ShopApplication;
import io.quarkiverse.modulith.events.messaging.deployment.fixtures.support.ThrottledBroker;
import io.quarkiverse.modulith.events.messaging.deployment.fixtures.support.ThrottledConnector;
import io.quarkiverse.modulith.events.messaging.deployment.fixtures.support.ThrottledSubscriber;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * The failure of a message the channel refuses ends up in the log, so it names the target and never the routing key,
 * which is event data.
 */
class RefusedMessageTest {

    private static final RoutingTarget TARGET = RoutingTarget.parse("orders::customer-4711");

    @RegisterExtension
    static final QuarkusExtensionTest test = ShopApplication.recordingStaticTargets(ShopApplication.create(
            ThrottledConnector.class, ThrottledSubscriber.class, ThrottledBroker.class))
            .overrideConfigKey("mp.messaging.outgoing.orders.connector", ThrottledConnector.NAME)
            .overrideConfigKey("mp.messaging.emitter.default-buffer-size", "2");

    @Inject
    EventExternalizationTransport transport;

    @Test
    void namesTheTargetWithoutTheKeyWhenTheChannelRefusesAMessage() {
        // arrange
        Stream.of("o-1", "o-2", "o-3")
                .forEach(id -> transport.externalize(new OrderPlaced(id, "acme"), TARGET, Map.of()));

        // act
        CompletableFuture<?> refused = transport.externalize(new OrderPlaced("o-4", "acme"), TARGET, Map.of())
                .toCompletableFuture();

        // assert
        assertThatThrownBy(refused::get).isInstanceOf(ExecutionException.class).cause()
                .isInstanceOf(IllegalStateException.class)
                .hasMessageStartingWith("Quarkus Messaging refused the message sent to orders: ")
                .satisfies(failure -> assertThat(failure.getMessage()).doesNotContain("customer-4711"));
    }
}
