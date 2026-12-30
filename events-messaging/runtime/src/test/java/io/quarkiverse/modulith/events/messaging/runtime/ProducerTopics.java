package io.quarkiverse.modulith.events.messaging.runtime;

import java.util.Map;
import java.util.Set;

import org.apache.pulsar.client.api.Consumer;
import org.apache.pulsar.client.api.Producer;
import org.apache.pulsar.client.api.PulsarClient;

import io.smallrye.reactive.messaging.pulsar.PulsarClientService;

/**
 * The Pulsar connector of an application whose outgoing Pulsar channels write to the given topics.
 */
record ProducerTopics(Map<String, String> topics) implements PulsarClientService {

    @Override
    @SuppressWarnings("unchecked")
    public <T> Producer<T> getProducer(String channel) {
        return topics.containsKey(channel) ? (Producer<T>) new TopicProducer(topics.get(channel)) : null;
    }

    @Override
    public Set<String> getProducerChannels() {
        return topics.keySet();
    }

    @Override
    public <T> Consumer<T> getConsumer(String channel) {
        throw new UnsupportedOperationException();
    }

    @Override
    public PulsarClient getClient(String channel) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Set<String> getConsumerChannels() {
        throw new UnsupportedOperationException();
    }
}
