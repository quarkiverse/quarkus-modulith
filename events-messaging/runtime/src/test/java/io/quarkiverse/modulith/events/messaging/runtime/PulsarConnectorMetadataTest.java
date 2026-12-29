package io.quarkiverse.modulith.events.messaging.runtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import io.quarkiverse.modulith.events.RoutingTarget;
import io.quarkiverse.modulith.events.messaging.impl.MessagingChannels;
import io.smallrye.reactive.messaging.pulsar.PulsarOutgoingMessageMetadata;

class PulsarConnectorMetadataTest {

    private static PulsarConnectorMetadata connector(String defaultChannel, Map<String, String> producerTopics) {
        PulsarConnectorMetadata connector = new PulsarConnectorMetadata();
        connector.pulsar = new ProducerTopics(producerTopics);
        connector.channels = new MessagingChannels(defaultChannel) {
        };
        return connector;
    }

    private static OutgoingRouting dynamic(String target) {
        return new OutgoingRouting(RoutingTarget.forTarget(target).andKey("o-1"), Map.of(), true, Optional.empty());
    }

    static Stream<Arguments> headerValues() {
        return Stream.of(
                Arguments.of("acme", "acme"),
                Arguments.of("", ""),
                Arguments.of(42, "42"),
                Arguments.of(true, "true"),
                Arguments.of(new byte[] { 1, 2, (byte) 0xFF }, "AQL/"),
                Arguments.of(new byte[0], ""));
    }

    @ParameterizedTest
    @MethodSource("headerValues")
    void writesHeaderValuesAsText(Object value, String expected) {
        // act
        Map<String, String> properties = PulsarConnectorMetadata.properties(Map.of("header", value));

        // assert
        assertThat(properties).isEqualTo(Map.of("header", expected));
    }

    @Test
    void leavesOutTheHeadersWhoseValueIsNullAndKeepsTheOrder() {
        // arrange
        Map<String, Object> headers = new LinkedHashMap<>();
        headers.put("tenant", "acme");
        headers.put("absent", null);
        headers.put("count", 2);

        // act
        Map<String, String> properties = PulsarConnectorMetadata.properties(headers);

        // assert
        assertThat(properties).containsExactly(Map.entry("tenant", "acme"), Map.entry("count", "2"));
    }

    @Test
    void usesTheKeyAsMessageKeyAndTheHeadersAsProperties() {
        // arrange
        PulsarConnectorMetadata connector = connector("fallback", Map.of("fallback", "elsewhere"));

        // act
        PulsarOutgoingMessageMetadata metadata = (PulsarOutgoingMessageMetadata) connector.create(new OutgoingRouting(
                RoutingTarget.forTarget("orders").andKey("o-1"), Map.of("tenant", "acme"), false,
                Optional.of("application/json")));

        // assert
        assertThat(metadata.hasKey()).isTrue();
        assertThat(metadata.getKey()).isEqualTo("o-1");
        assertThat(metadata.getKeyBytes()).isNull();
        assertThat(metadata.getProperties()).isEqualTo(Map.of("tenant", "acme"));
        assertThat(metadata.getOrderingKey()).isNull();
        assertThat(metadata.getEventTime()).isNull();
    }

    @Test
    void sendsWithoutKeyWhenTheTargetHasNone() {
        // arrange
        PulsarConnectorMetadata connector = connector(null, Map.of());

        // act
        PulsarOutgoingMessageMetadata metadata = (PulsarOutgoingMessageMetadata) connector.create(
                new OutgoingRouting(RoutingTarget.forTarget("orders"), new HashMap<>(), false, Optional.empty()));

        // assert
        assertThat(metadata.hasKey()).isFalse();
        assertThat(metadata.getProperties()).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({
            "eu-orders,eu-orders",
            "eu-orders,persistent://public/default/eu-orders",
            "persistent://public/default/eu-orders,eu-orders",
            "public/default/eu-orders,persistent://public/default/eu-orders",
            "non-persistent://acme/shop/eu-orders,non-persistent://acme/shop/eu-orders" })
    void sendsADynamicTargetThatNamesTheTopicOfTheDefaultChannel(String target, String topic) {
        // arrange
        PulsarConnectorMetadata connector = connector("fallback", Map.of("fallback", topic));

        // act
        PulsarOutgoingMessageMetadata metadata = (PulsarOutgoingMessageMetadata) connector.create(dynamic(target));

        // assert
        assertThat(metadata.getKey()).isEqualTo("o-1");
    }

    @ParameterizedTest
    @CsvSource({
            "us-orders,persistent://public/default/eu-orders",
            "eu-orders,non-persistent://public/default/eu-orders",
            "eu-orders,persistent://acme/default/eu-orders",
            "a/b,persistent://public/default/eu-orders",
            "kafka://public/default/eu-orders,persistent://public/default/eu-orders" })
    void failsADynamicTargetThatTheProducerOfTheDefaultChannelCannotReach(String target, String topic) {
        // arrange
        PulsarConnectorMetadata connector = connector("fallback", Map.of("fallback", topic));

        // act & assert
        assertThatThrownBy(() -> connector.create(dynamic(target)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Pulsar cannot address a topic per message: the routing target " + target
                        + " goes through the default channel fallback, whose producer writes to " + topic
                        + ". Add the target to quarkus.modulith.events.messaging.channels, so that it gets a channel"
                        + " and a producer of its own");
    }

    @Test
    void leavesADynamicTargetToTheConnectorOfADefaultChannelThatIsNotPulsar() {
        // arrange
        PulsarConnectorMetadata connector = connector("fallback", Map.of("orders", "orders"));

        // act
        PulsarOutgoingMessageMetadata metadata = (PulsarOutgoingMessageMetadata) connector.create(dynamic("eu-orders"));

        // assert
        assertThat(metadata.getKey()).isEqualTo("o-1");
    }

    @Test
    void checksNoTopicWithoutDefaultChannel() {
        // arrange
        PulsarConnectorMetadata connector = connector(null, Map.of("orders", "orders"));

        // act
        PulsarOutgoingMessageMetadata metadata = (PulsarOutgoingMessageMetadata) connector.create(dynamic("eu-orders"));

        // assert
        assertThat(metadata.getKey()).isEqualTo("o-1");
    }
}
