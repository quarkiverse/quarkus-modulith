package io.quarkiverse.modulith.events.deployment;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.events.core.EventSerializer;
import io.quarkiverse.modulith.events.deployment.fixtures.FixedSerializer;
import io.quarkiverse.modulith.events.deployment.fixtures.Shipped;
import io.quarkiverse.modulith.events.jackson.JacksonEventSerializer;
import io.quarkiverse.modulith.events.jsonb.JsonbEventSerializer;
import io.quarkus.arc.Arc;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * An {@code EventSerializer} bean of the application replaces the default, which stays registered as a reserve bean.
 */
public class CustomEventSerializerTest {

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(Shipped.class, FixedSerializer.class))
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false")
            .overrideConfigKey("quarkus.modulith.events.serializer", "jsonb");

    @Inject
    EventSerializer serializer;

    @Test
    void theApplicationSerializerReplacesTheDefault() {
        // act
        Object serialized = serializer.serialize(new Shipped("o-1", 2));
        boolean jsonb = Arc.container().instance(JsonbEventSerializer.class).isAvailable();
        boolean jackson = Arc.container().instance(JacksonEventSerializer.class).isAvailable();

        // assert
        assertThat(serializer).isInstanceOf(FixedSerializer.class);
        assertThat(serialized).isEqualTo("fixed");
        assertThat(jsonb).isTrue();
        assertThat(jackson).isFalse();
    }
}
