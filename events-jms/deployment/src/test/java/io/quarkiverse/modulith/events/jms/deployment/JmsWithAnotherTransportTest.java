package io.quarkiverse.modulith.events.jms.deployment;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.events.externalization.EventExternalizationTransport;
import io.quarkiverse.modulith.events.externalization.runtime.FanOutTransport;
import io.quarkiverse.modulith.events.jms.deployment.fixtures.shop.order.OrderPlaced;
import io.quarkiverse.modulith.events.jms.deployment.fixtures.support.FakeConnectionFactory;
import io.quarkiverse.modulith.events.jms.deployment.fixtures.support.OtherExtensionTransport;
import io.quarkiverse.modulith.events.jms.runtime.JmsEventExternalizationTransport;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * Next to the transport of another extension, events go to JMS and to the other transport.
 */
class JmsWithAnotherTransportTest {

    @RegisterExtension
    static final QuarkusExtensionTest test = new QuarkusExtensionTest()
            .withApplicationRoot(archive -> archive.addClasses(OrderPlaced.class, FakeConnectionFactory.class,
                    OtherExtensionTransport.class))
            .overrideConfigKey("quarkus.modulith.base-package", "io.quarkiverse.modulith.events.jms.deployment.fixtures.shop")
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false");

    @Inject
    EventExternalizationTransport transport;

    @Test
    void sendsThroughTheJmsTransportAndTheOtherOne() {
        // act
        Class<?> type = transport.getClass();

        // assert
        assertThat(type).isEqualTo(FanOutTransport.class);
        assertThat(((FanOutTransport) transport).transports()).hasSize(2)
                .hasAtLeastOneElementOfType(JmsEventExternalizationTransport.class)
                .hasAtLeastOneElementOfType(OtherExtensionTransport.class);
    }
}
