package io.quarkiverse.modulith.events.runtime;

import java.util.List;
import java.util.Optional;

import io.quarkiverse.modulith.events.config.EventSerializationConfig;

record FakeSerializationConfig(boolean restrictTypes,
        Optional<List<String>> additionalTypes) implements EventSerializationConfig {
}
