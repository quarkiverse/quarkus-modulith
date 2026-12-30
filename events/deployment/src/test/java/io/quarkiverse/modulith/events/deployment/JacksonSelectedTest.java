package io.quarkiverse.modulith.events.deployment;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.events.core.EventSerializer;
import io.quarkiverse.modulith.events.jackson.JacksonEventSerializer;
import io.quarkiverse.modulith.events.jsonb.JsonbEventSerializer;
import io.quarkus.arc.Arc;
import io.quarkus.test.QuarkusExtensionTest;

public class JacksonSelectedTest {

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withEmptyApplication()
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false")
            .overrideConfigKey("quarkus.modulith.events.serializer", "jackson");

    @Inject
    EventSerializer serializer;

    @Test
    void registersTheJacksonSerializerOnly() {
        // act
        boolean jsonb = Arc.container().instance(JsonbEventSerializer.class).isAvailable();

        // assert
        assertThat(serializer).isInstanceOf(JacksonEventSerializer.class);
        assertThat(jsonb).isFalse();
    }
}
