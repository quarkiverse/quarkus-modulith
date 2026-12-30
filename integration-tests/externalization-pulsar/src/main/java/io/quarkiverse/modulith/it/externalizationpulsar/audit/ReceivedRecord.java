package io.quarkiverse.modulith.it.externalizationpulsar.audit;

import java.util.Map;

public record ReceivedRecord(String topic, String key, Map<String, String> properties, String value) {
}
