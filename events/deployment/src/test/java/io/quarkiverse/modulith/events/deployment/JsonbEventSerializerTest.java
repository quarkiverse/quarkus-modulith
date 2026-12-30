package io.quarkiverse.modulith.events.deployment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.events.core.EventSerializer;
import io.quarkiverse.modulith.events.deployment.fixtures.Address;
import io.quarkiverse.modulith.events.deployment.fixtures.Parcel;
import io.quarkiverse.modulith.events.deployment.fixtures.Shipment;
import io.quarkiverse.modulith.events.deployment.fixtures.Shipped;
import io.quarkiverse.modulith.events.deployment.fixtures.Unwritable;
import io.quarkiverse.modulith.events.jackson.JacksonEventSerializer;
import io.quarkiverse.modulith.events.jsonb.JsonbEventSerializer;
import io.quarkus.arc.Arc;
import io.quarkus.test.QuarkusExtensionTest;

public class JsonbEventSerializerTest {

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(Shipped.class, Unwritable.class, Parcel.class, Address.class,
                    Shipment.class))
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false")
            .overrideConfigKey("quarkus.modulith.events.serializer", "jsonb");

    @Inject
    EventSerializer serializer;

    @Test
    void registersTheJsonbSerializerOnly() {
        // act
        boolean jackson = Arc.container().instance(JacksonEventSerializer.class).isAvailable();

        // assert
        assertThat(serializer).isInstanceOf(JsonbEventSerializer.class);
        assertThat(jackson).isFalse();
    }

    @Test
    void roundTripsEvents() {
        // arrange
        Shipped event = new Shipped("o-1", 2);

        // act
        Object json = serializer.serialize(event);
        Shipped read = serializer.deserialize(json, Shipped.class);

        // assert
        assertThat(json).isEqualTo("{\"orderId\":\"o-1\",\"parcels\":2}");
        assertThat(read).isEqualTo(event);
    }

    @Test
    void roundTripsNestedRecordsAndCollections() {
        // arrange
        Parcel event = new Parcel("p-1", new Address("Main St 1"), List.of("book", "pen"));

        // act
        Object json = serializer.serialize(event);
        Parcel read = serializer.deserialize(json, Parcel.class);

        // assert
        assertThat(json)
                .isEqualTo("{\"address\":{\"street\":\"Main St 1\"},\"id\":\"p-1\",\"items\":[\"book\",\"pen\"]}");
        assertThat(read).isEqualTo(event);
    }

    @Test
    void reportsEventsItCannotWrite() {
        // arrange
        Unwritable event = new Unwritable();

        // act & assert
        assertThatThrownBy(() -> serializer.serialize(event))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Cannot serialize event " + Unwritable.class.getName());
    }

    @Test
    void reportsEventsItCannotRead() {
        // act & assert
        assertThatThrownBy(() -> serializer.deserialize("not json", Shipped.class))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Cannot read an event of type " + Shipped.class.getName());
    }
}
