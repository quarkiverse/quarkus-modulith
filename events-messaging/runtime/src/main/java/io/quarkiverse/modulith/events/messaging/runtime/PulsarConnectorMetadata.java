package io.quarkiverse.modulith.events.messaging.runtime;

import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import org.apache.pulsar.client.api.Producer;
import org.apache.pulsar.common.naming.TopicName;

import io.quarkiverse.modulith.events.messaging.impl.MessagingChannels;
import io.smallrye.reactive.messaging.pulsar.PulsarClientService;
import io.smallrye.reactive.messaging.pulsar.PulsarOutgoingMessageMetadata;
import io.smallrye.reactive.messaging.pulsar.PulsarOutgoingMessageMetadata.PulsarOutgoingMessageMetadataBuilder;

/**
 * Pulsar metadata: the routing key becomes the message key and the headers become message properties. The topic is
 * the one of the channel, which defaults to the channel name, that is, the target: a Pulsar producer is bound to one
 * topic and the connector has no topic per message. A target sent through the default channel must therefore name the
 * topic of that channel, otherwise the send fails instead of reaching another topic. Registered only with
 * {@code quarkus-messaging-pulsar}.
 */
@Singleton
public class PulsarConnectorMetadata implements ConnectorMetadata {

    @Inject
    PulsarClientService pulsar;

    @Inject
    MessagingChannels channels;

    @Override
    public Object create(OutgoingRouting routing) {
        if (routing.dynamicTarget()) {
            requireTopicOfDefaultChannel(routing.target().getTarget());
        }
        PulsarOutgoingMessageMetadataBuilder builder = PulsarOutgoingMessageMetadata.builder()
                .withProperties(properties(routing.headers()));
        routing.target().getKey().ifPresent(builder::withKey);
        return builder.build();
    }

    /**
     * Fails when the default channel is a Pulsar channel whose producer writes to another topic than the target. A
     * default channel of another connector addresses the target itself.
     */
    private void requireTopicOfDefaultChannel(String target) {
        channels.defaultChannelName().ifPresent(channel -> topic(channel).ifPresent(topic -> {
            if (!sameTopic(target, topic)) {
                throw new IllegalStateException("Pulsar cannot address a topic per message: the routing target "
                        + target + " goes through the default channel " + channel + ", whose producer writes to "
                        + topic + ". Add the target to quarkus.modulith.events.messaging.channels, so that it gets"
                        + " a channel and a producer of its own");
            }
        }));
    }

    /**
     * @return the topic the producer of the channel writes to, empty when the channel is not a Pulsar channel
     */
    private Optional<String> topic(String channel) {
        Producer<?> producer = pulsar.getProducer(channel);
        return Optional.ofNullable(producer).map(Producer::getTopic);
    }

    /**
     * @return whether both names denote one topic: {@code orders} is {@code persistent://public/default/orders}. A
     *         target that is no topic name equals none
     */
    static boolean sameTopic(String target, String topic) {
        try {
            return TopicName.toFullTopicName(target).equals(TopicName.toFullTopicName(topic));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * @return message properties, which are text: strings as they are, byte arrays in Base64, other values as their
     *         string form, without the headers whose value is {@code null}, which Pulsar rejects
     */
    static Map<String, String> properties(Map<String, Object> headers) {
        Map<String, String> properties = new LinkedHashMap<>();
        headers.forEach((name, value) -> {
            if (Objects.nonNull(value)) {
                properties.put(name, text(value));
            }
        });
        return properties;
    }

    private static String text(Object value) {
        return value instanceof byte[] bytes ? Base64.getEncoder().encodeToString(bytes) : value.toString();
    }
}
