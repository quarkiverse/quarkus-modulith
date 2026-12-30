package io.quarkiverse.modulith.events.messaging.runtime;

import java.util.concurrent.CompletableFuture;

import org.apache.pulsar.client.api.MessageId;
import org.apache.pulsar.client.api.Producer;
import org.apache.pulsar.client.api.ProducerStats;
import org.apache.pulsar.client.api.Schema;
import org.apache.pulsar.client.api.TypedMessageBuilder;
import org.apache.pulsar.client.api.transaction.Transaction;

/**
 * A producer that only knows its topic.
 */
record TopicProducer(String topic) implements Producer<Object> {

    @Override
    public String getTopic() {
        return topic;
    }

    @Override
    public String getProducerName() {
        throw new UnsupportedOperationException();
    }

    @Override
    public MessageId send(Object message) {
        throw new UnsupportedOperationException();
    }

    @Override
    public CompletableFuture<MessageId> sendAsync(Object message) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void flush() {
        throw new UnsupportedOperationException();
    }

    @Override
    public CompletableFuture<Void> flushAsync() {
        throw new UnsupportedOperationException();
    }

    @Override
    public TypedMessageBuilder<Object> newMessage() {
        throw new UnsupportedOperationException();
    }

    @Override
    public <V> TypedMessageBuilder<V> newMessage(Schema<V> schema) {
        throw new UnsupportedOperationException();
    }

    @Override
    public TypedMessageBuilder<Object> newMessage(Transaction transaction) {
        throw new UnsupportedOperationException();
    }

    @Override
    public <V> TypedMessageBuilder<V> newMessage(Schema<V> schema, Transaction transaction) {
        throw new UnsupportedOperationException();
    }

    @Override
    public long getLastSequenceId() {
        throw new UnsupportedOperationException();
    }

    @Override
    public ProducerStats getStats() {
        throw new UnsupportedOperationException();
    }

    @Override
    public void close() {
        throw new UnsupportedOperationException();
    }

    @Override
    public CompletableFuture<Void> closeAsync() {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean isConnected() {
        throw new UnsupportedOperationException();
    }

    @Override
    public long getLastDisconnectedTimestamp() {
        throw new UnsupportedOperationException();
    }

    @Override
    public int getNumOfPartitions() {
        throw new UnsupportedOperationException();
    }
}
