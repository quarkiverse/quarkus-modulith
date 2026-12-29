package io.quarkiverse.modulith.events.deployment.externalization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.Map;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.events.RoutingTarget;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.mapped.Customer;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.mapped.CustomerMessage;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.mapped.CustomerRegistered;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.mapped.Customers;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.support.ExternalizedEvents;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.support.RecordingTransport;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.support.SentMessage;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * Spring Modulith GH-1896: target and key expressions, including the ones that call a bean, are evaluated against the
 * original event also when the configuration maps the event to a payload of another type.
 */
class MappedEventRoutingTest {

    @RegisterExtension
    static final QuarkusExtensionTest test = new QuarkusExtensionTest()
            .withApplicationRoot(archive -> archive.addPackages(true, Customers.class.getPackage().getName())
                    .addClasses(RecordingTransport.class, SentMessage.class, ExternalizedEvents.class))
            .overrideConfigKey("quarkus.modulith.base-package", Customers.PACKAGE)
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false");

    @Inject
    Customers customers;

    @Inject
    RecordingTransport transport;

    @Inject
    ExternalizedEvents externalized;

    @Test
    void evaluatesRoutingExpressionsOnTheOriginalEventOfAMappedPayload() {
        // arrange
        CustomerRegistered event = new CustomerRegistered(new Customer("c-1", "emea"));

        // act
        customers.register(event);

        // assert
        await().atMost(Duration.ofSeconds(5)).until(() -> externalized.received().size() == 1);
        assertThat(transport.sent()).containsExactly(new SentMessage(new CustomerMessage("registered c-1"),
                RoutingTarget.parse("emea-customers::key-c-1"), Map.of()));
        assertThat(externalized.received().get(0).getEvent()).isEqualTo(event);
        assertThat(externalized.received().get(0).getMapped()).isEqualTo(new CustomerMessage("registered c-1"));
    }
}
