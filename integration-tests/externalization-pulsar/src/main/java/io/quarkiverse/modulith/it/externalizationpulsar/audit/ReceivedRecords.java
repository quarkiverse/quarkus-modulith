package io.quarkiverse.modulith.it.externalizationpulsar.audit;

import java.util.List;
import java.util.TreeMap;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.CopyOnWriteArrayList;

import jakarta.enterprise.context.ApplicationScoped;

import org.eclipse.microprofile.reactive.messaging.Incoming;
import org.eclipse.microprofile.reactive.messaging.Message;

import io.smallrye.reactive.messaging.pulsar.PulsarIncomingMessageMetadata;

@ApplicationScoped
public class ReceivedRecords {

    private final List<ReceivedRecord> records = new CopyOnWriteArrayList<>();

    @Incoming("orders-in")
    public CompletionStage<Void> orders(Message<String> message) {
        return receive(message);
    }

    @Incoming("shipments-in")
    public CompletionStage<Void> shipments(Message<String> message) {
        return receive(message);
    }

    @Incoming("eu-orders-in")
    public CompletionStage<Void> euOrders(Message<String> message) {
        return receive(message);
    }

    private CompletionStage<Void> receive(Message<String> message) {
        PulsarIncomingMessageMetadata metadata = message.getMetadata(PulsarIncomingMessageMetadata.class)
                .orElseThrow();
        records.add(new ReceivedRecord(metadata.getTopicName(), metadata.getKey(),
                new TreeMap<>(metadata.getProperties()), message.getPayload()));
        return message.ack();
    }

    public List<ReceivedRecord> records() {
        return List.copyOf(records);
    }

    public void clear() {
        records.clear();
    }
}
