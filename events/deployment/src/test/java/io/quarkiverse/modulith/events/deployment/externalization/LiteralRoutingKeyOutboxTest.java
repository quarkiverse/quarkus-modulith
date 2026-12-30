package io.quarkiverse.modulith.events.deployment.externalization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.events.RoutingTarget;
import io.quarkiverse.modulith.events.core.EventPublicationRepository;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.literal.LiteralKeyConfiguration;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.shop.order.OrderCancelled;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.shop.order.OrderPlaced;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.shop.order.OrderService;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.support.RecordingTransport;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.support.Repositories;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.support.SentMessage;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * In outbox mode a key that reads like an expression must not stop the drain: the events behind it are sent too.
 */
class LiteralRoutingKeyOutboxTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    @RegisterExtension
    static final QuarkusExtensionTest test = new QuarkusExtensionTest()
            .withApplicationRoot(archive -> archive.addPackages(true, OrderPlaced.class.getPackage().getName())
                    .addClasses(RecordingTransport.class, SentMessage.class, Repositories.class,
                            LiteralKeyConfiguration.class))
            .overrideConfigKey("quarkus.modulith.base-package", LiteralKeyConfiguration.SHOP)
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false")
            .overrideConfigKey("quarkus.modulith.events.externalization.mode", "outbox")
            .overrideConfigKey("quarkus.modulith.events.externalization.outbox.interval", "200ms");

    @Inject
    OrderService orders;

    @Inject
    RecordingTransport transport;

    @Inject
    EventPublicationRepository repository;

    @Test
    void drainsEventsWhoseKeysReadLikeExpressions() {
        // act
        orders.placeInTransaction(new OrderPlaced("o-1", 1));
        orders.cancel(new OrderCancelled("o-2"));
        orders.placeInTransaction(new OrderPlaced("o-3", 1));

        // assert
        await().atMost(TIMEOUT).until(() -> repository.findCompletedPublications().size() == 3);
        assertThat(transport.sent()).extracting(SentMessage::target).extracting(RoutingTarget::toString)
                .containsExactly("orders::{\"order\":\"o-1\"}", "order.OrderCancelled::#{o-2}",
                        "orders::{\"order\":\"o-3\"}");
        assertThat(repository.findIncompletePublications()).isEmpty();
    }
}
