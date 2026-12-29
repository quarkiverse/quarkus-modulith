package io.quarkiverse.modulith.it.externalizationpulsar.audit;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;

import org.apache.pulsar.client.api.MessageId;

import io.quarkiverse.modulith.events.EventExternalized;

@ApplicationScoped
public class ExternalizedRecords {

    private final List<ExternalizedRecord> records = new CopyOnWriteArrayList<>();

    void on(@Observes EventExternalized<?, ?> event) {
        records.add(new ExternalizedRecord(event.getTarget().toString(),
                event.getBrokerResult() instanceof MessageId ? "MessageId" : "other"));
    }

    public List<ExternalizedRecord> records() {
        return List.copyOf(records);
    }

    public void clear() {
        records.clear();
    }
}
