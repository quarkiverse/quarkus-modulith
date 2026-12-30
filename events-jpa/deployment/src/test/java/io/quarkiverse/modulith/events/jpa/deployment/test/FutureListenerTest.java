package io.quarkiverse.modulith.events.jpa.deployment.test;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.events.CompletedEventPublications;
import io.quarkiverse.modulith.events.EventPublication;
import io.quarkiverse.modulith.events.EventPublication.Status;
import io.quarkiverse.modulith.events.IncompleteEventPublications;
import io.quarkiverse.modulith.events.jpa.deployment.fixtures.BillingApplication;
import io.quarkiverse.modulith.events.jpa.deployment.fixtures.order.OrderService;
import io.quarkiverse.modulith.events.jpa.deployment.futures.FutureListeners;
import io.quarkiverse.modulith.runtime.events.ModuleEventDispatcher;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * Listeners returning a {@code CompletionStage} or a {@code Uni}, with the JPA store: the publication is completed
 * when the result completes, and failed when it fails.
 */
public class FutureListenerTest {

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addPackages(true, BillingApplication.class.getPackage())
                    .addPackage(FutureListeners.class.getPackage()))
            .withConfigurationResource("application-h2.properties")
            .overrideConfigKey("quarkus.http.test-port", "0");

    @Inject
    OrderService orders;

    @Inject
    IncompleteEventPublications incomplete;

    @Inject
    CompletedEventPublications completed;

    @Inject
    ModuleEventDispatcher dispatcher;

    @Test
    void completesThePublicationWhenTheResultOfTheListenerCompletes() throws InterruptedException {
        // arrange
        String order = "future-1";

        // act
        orders.place(order, 1);
        boolean returned = FutureListeners.RETURNED.await(60, TimeUnit.SECONDS);
        List<String> incompleteWhilePending = listenerIds(incomplete.findIncompletePublications());
        List<String> completedWhilePending = listenerIds(completed.findAll());
        FutureListeners.ASYNC.complete("done");
        FutureListeners.SYNC.complete("done");
        boolean idle = dispatcher.awaitIdle(Duration.ofSeconds(60));

        // assert
        assertThat(returned).isTrue();
        assertThat(incompleteWhilePending).contains("future-async", "future-sync");
        assertThat(completedWhilePending).doesNotContain("future-async", "future-sync", "future-failing");
        assertThat(idle).isTrue();
        assertThat(FutureListeners.SUBSCRIBED).containsExactly(order);
        assertThat(listenerIds(completed.findAll())).containsExactlyInAnyOrder("invoice.on-order-placed",
                "future-async", "future-sync", "uni");
        assertThat(incomplete.findIncompletePublications()).singleElement().satisfies(p -> {
            assertThat(p.getListenerId()).isEqualTo("future-failing");
            assertThat(p.getStatus()).isEqualTo(Status.FAILED);
            assertThat(p.getCompletionDate()).isEmpty();
        });
    }

    private static List<String> listenerIds(List<? extends EventPublication> publications) {
        return publications.stream().map(EventPublication::getListenerId).toList();
    }
}
