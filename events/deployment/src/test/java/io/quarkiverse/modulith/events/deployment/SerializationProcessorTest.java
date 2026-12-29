package io.quarkiverse.modulith.events.deployment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import jakarta.transaction.Transactional.TxType;

import org.jboss.jandex.DotName;
import org.jboss.jandex.Index;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.quarkiverse.modulith.events.deployment.externalization.ExternalizedTypeBuildItem;
import io.quarkiverse.modulith.events.deployment.fixtures.FixedSerializer;
import io.quarkiverse.modulith.events.deployment.fixtures.Shipped;
import io.quarkiverse.modulith.runtime.events.ListenerData;
import io.quarkus.deployment.Capability;
import io.quarkus.runtime.configuration.ConfigurationException;

class SerializationProcessorTest {

    static Set<String> capabilities(boolean jackson, boolean jsonb) {
        return Set.of(jackson ? Capability.JACKSON : "no-jackson", jsonb ? Capability.JSONB : "no-jsonb");
    }

    @ParameterizedTest
    @CsvSource({
            "AUTO, true, true, false, JACKSON",
            "AUTO, true, false, false, JACKSON",
            "AUTO, true, true, true, JACKSON",
            "AUTO, false, true, false, JSONB",
            "AUTO, false, true, true, JSONB",
            "JACKSON, true, true, false, JACKSON",
            "JACKSON, true, false, true, JACKSON",
            "JSONB, true, true, false, JSONB",
            "JSONB, false, true, false, JSONB" })
    void selectsTheSerializer(EventSerializerKind configured, boolean jackson, boolean jsonb, boolean applicationSerializer,
            EventSerializerKind expected) {
        // arrange
        Set<String> present = capabilities(jackson, jsonb);

        // act
        Optional<EventSerializerKind> selected = SerializationProcessor.select(configured, present::contains,
                applicationSerializer);

        // assert
        assertThat(selected).contains(expected);
    }

    @Test
    void registersNoDefaultWhenTheApplicationSerializesWithoutAJsonLibrary() {
        // arrange
        Set<String> present = capabilities(false, false);

        // act
        Optional<EventSerializerKind> selected = SerializationProcessor.select(EventSerializerKind.AUTO,
                present::contains, true);

        // assert
        assertThat(selected).isEmpty();
    }

    @Test
    void failsTheBuildWithoutAnyJsonLibrary() {
        // arrange
        Set<String> present = capabilities(false, false);

        // act & assert
        assertThatThrownBy(() -> SerializationProcessor.select(EventSerializerKind.AUTO, present::contains, false))
                .isInstanceOf(ConfigurationException.class)
                .hasMessage("Quarkus Modulith serializes events to JSON and found no JSON library: add"
                        + " io.quarkus:quarkus-jackson or io.quarkus:quarkus-jsonb, or declare an EventSerializer bean");
    }

    @ParameterizedTest
    @CsvSource({ "JACKSON, false, true, jackson, quarkus-jackson", "JSONB, true, false, jsonb, quarkus-jsonb",
            "JSONB, false, false, jsonb, quarkus-jsonb" })
    void failsTheBuildWhenTheExtensionOfTheConfiguredSerializerIsMissing(EventSerializerKind configured,
            boolean jackson, boolean jsonb, String value, String extension) {
        // arrange
        Set<String> present = capabilities(jackson, jsonb);

        // act & assert
        assertThatThrownBy(() -> SerializationProcessor.select(configured, present::contains, true))
                .isInstanceOf(ConfigurationException.class)
                .hasMessage("quarkus.modulith.events.serializer=" + value + " needs the " + extension
                        + " extension, which is not part of the application: add io.quarkus:" + extension
                        + ", or set the property to auto");
    }

    @Test
    void namesTheSerializerBeansWithoutLinkingTheirLibraries() {
        // act
        String jackson = EventSerializerKind.JACKSON.beanClass();
        String jsonb = EventSerializerKind.JSONB.beanClass();

        // assert
        assertThat(jackson).isEqualTo("io.quarkiverse.modulith.events.jackson.JacksonEventSerializer");
        assertThat(jsonb).isEqualTo("io.quarkiverse.modulith.events.jsonb.JsonbEventSerializer");
        assertThat(EventSerializerKind.JACKSON.capability()).isEqualTo("io.quarkus.jackson");
        assertThat(EventSerializerKind.JSONB.capability()).isEqualTo("io.quarkus.jsonb");
    }

    @Test
    void findsASerializerOfTheApplication() throws IOException {
        // arrange
        Index with = Index.of(FixedSerializer.class, Shipped.class);
        Index without = Index.of(Shipped.class);

        // act
        boolean found = SerializationProcessor.hasApplicationSerializer(with);
        boolean missing = SerializationProcessor.hasApplicationSerializer(without);

        // assert
        assertThat(found).isTrue();
        assertThat(missing).isFalse();
    }

    @Test
    void collectsTheTypesOfListenersObserversAndExternalization() {
        // arrange
        ListenerData listener = new ListenerData("billing.on-order", "Billing", "on", "com.acme.OrderPlaced", "billing",
                true, "Invoker", "com.acme.OrderPlaced", "", TxType.REQUIRES_NEW, false);
        ListenerData sameType = new ListenerData("audit.on-order", "Audit", "on", "com.acme.OrderPlaced", "audit", true,
                "Invoker", "com.acme.OrderPlaced", "", TxType.REQUIRES_NEW, false);
        Set<DotName> observed = Set.of(DotName.createSimple("com.acme.Shipment"));
        List<ExternalizedTypeBuildItem> externalized = List.of(
                new ExternalizedTypeBuildItem("com.acme.Parcel", "parcels", Optional.of("parcels")));

        // act
        Set<String> names = SerializationProcessor.listenedTypes(List.of(listener, sameType), observed, true,
                externalized);
        Set<String> withDefaultConfiguration = SerializationProcessor.listenedTypes(List.of(listener, sameType),
                observed, false, externalized);

        // assert
        assertThat(names).containsExactlyInAnyOrder("com.acme.OrderPlaced", "com.acme.Shipment", "com.acme.Parcel");
        assertThat(withDefaultConfiguration).containsExactlyInAnyOrder("com.acme.OrderPlaced", "com.acme.Parcel");
    }

    @Test
    void collectsNothingWithoutListeners() {
        // act
        Set<String> names = SerializationProcessor.listenedTypes(List.of(), Set.of(), true, List.of());

        // assert
        assertThat(names).isEmpty();
    }
}
