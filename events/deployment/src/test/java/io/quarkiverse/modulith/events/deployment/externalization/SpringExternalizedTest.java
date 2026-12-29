package io.quarkiverse.modulith.events.deployment.externalization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.Map;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.events.RoutingTarget;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.spring.SpringOrderPlaced;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.spring.SpringOrderShipped;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.spring.SpringOrders;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.support.RecordingTransport;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.support.SentMessage;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * Events that keep Spring Modulith's own {@code @Externalized} are externalized, their expressions compiled.
 */
class SpringExternalizedTest {

    @RegisterExtension
    static final QuarkusExtensionTest test = new QuarkusExtensionTest()
            .withApplicationRoot(archive -> archive.addPackages(true, SpringOrderPlaced.class.getPackage().getName())
                    .addClasses(RecordingTransport.class, SentMessage.class,
                            org.springframework.modulith.events.Externalized.class))
            .overrideConfigKey("quarkus.modulith.base-package",
                    "io.quarkiverse.modulith.events.deployment.externalization.fixtures")
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false");

    @Inject
    SpringOrders orders;

    @Inject
    RecordingTransport transport;

    @Test
    void externalizesTypesAnnotatedWithSpringModulithsAnnotation() {
        // act
        orders.place(new SpringOrderPlaced("o-1"));
        orders.ship(new SpringOrderShipped("o-1"));

        // assert
        await().atMost(Duration.ofSeconds(5)).until(() -> transport.sent().size() == 2);
        assertThat(transport.sent()).containsExactlyInAnyOrder(
                new SentMessage(new SpringOrderPlaced("o-1"), RoutingTarget.parse("spring-orders::o-1"), Map.of()),
                new SentMessage(new SpringOrderShipped("o-1"), RoutingTarget.forTarget("spring.SpringOrderShipped"),
                        Map.of()));
    }
}
