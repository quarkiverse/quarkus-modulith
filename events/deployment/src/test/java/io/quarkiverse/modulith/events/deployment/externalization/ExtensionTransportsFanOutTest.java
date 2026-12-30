package io.quarkiverse.modulith.events.deployment.externalization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;

import jakarta.inject.Inject;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.events.EventPublication.Status;
import io.quarkiverse.modulith.events.core.EventPublicationRepository;
import io.quarkiverse.modulith.events.core.TargetEventPublication;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.fanout.Brokers;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.fanout.FirstExtensionTransport;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.fanout.QualifiedTransport;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.fanout.SecondExtensionTransport;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.fanout.SideChannel;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.shop.order.OrderPlaced;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.shop.order.OrderService;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.support.ExternalizedEvents;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.support.Repositories;
import io.quarkiverse.modulith.events.externalization.EventExternalizationTransport;
import io.quarkiverse.modulith.events.externalization.runtime.FanOutTransport;
import io.quarkiverse.modulith.events.spi.EventRedelivery;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * Two transports declared like those of two transport extensions, as with {@code quarkus-modulith-events-messaging}
 * and {@code quarkus-modulith-events-jms} together: every event goes to both.
 */
class ExtensionTransportsFanOutTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    @RegisterExtension
    static final QuarkusExtensionTest test = new QuarkusExtensionTest()
            .withApplicationRoot(archive -> archive.addPackages(true, OrderPlaced.class.getPackage().getName())
                    .addClasses(FirstExtensionTransport.class, SecondExtensionTransport.class,
                            QualifiedTransport.class, SideChannel.class, Brokers.class, Repositories.class,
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
    EventPublicationRepository repository;

    @Inject
    EventRedelivery redelivery;

    @Inject
    EventExternalizationTransport transport;

    @BeforeEach
    void reset() {
        brokers.reset();
        externalized.reset();
        repository.deletePublications(repository.findIncompletePublications().stream()
                .map(TargetEventPublication::getIdentifier).toList());
        repository.deleteCompletedPublications();
    }

    @Test
    void sendsEveryEventThroughBothTransportsAndCompletesOnePublication() {
        // act
        orders.place(new OrderPlaced("o-1", 1));

        // assert
        await().atMost(TIMEOUT).until(() -> repository.findCompletedPublications().size() == 1);
        assertThat(brokers.sent()).containsExactlyInAnyOrder("first:" + new OrderPlaced("o-1", 1),
                "second:" + new OrderPlaced("o-1", 1));
        assertThat(externalized.brokerResults()).containsExactlyInAnyOrder("first-ack", "second-ack");
        assertThat(transport).isInstanceOf(FanOutTransport.class);
        assertThat(((FanOutTransport) transport).transports()).extracting(each -> each.getClass().getSimpleName())
                .satisfiesExactly(first -> assertThat(first).startsWith("FirstExtensionTransport"),
                        second -> assertThat(second).startsWith("SecondExtensionTransport"));
    }

    @Test
    void keepsThePublicationIncompleteWhenOneTransportFailsAndSendsThroughBothAgainWhenResubmitted() {
        // arrange
        OrderPlaced event = new OrderPlaced("o-2", 1);
        brokers.down("second");
        orders.place(event);
        await().atMost(TIMEOUT).until(() -> repository.findByStatus(Status.FAILED).size() == 1);
        TargetEventPublication failed = repository.findByStatus(Status.FAILED).get(0);
        brokers.reset();

        // act
        boolean redelivered = redelivery.redeliver(failed.getIdentifier(), failed.getListenerId(), event);

        // assert
        await().atMost(TIMEOUT).until(() -> repository.findCompletedPublications().size() == 1);
        assertThat(redelivered).isTrue();
        assertThat(brokers.sent()).containsExactlyInAnyOrder("first:" + event, "second:" + event);
        assertThat(externalized.brokerResults()).containsExactlyInAnyOrder("first-ack", "first-ack", "second-ack");
    }
}
