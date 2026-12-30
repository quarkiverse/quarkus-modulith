package io.quarkiverse.modulith.events.deployment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import io.quarkiverse.modulith.events.EventPublication.Status;
import io.quarkiverse.modulith.events.core.EventTypes;
import io.quarkiverse.modulith.events.core.PublicationTargetIdentifier;
import io.quarkiverse.modulith.events.core.StoredPublication;
import io.quarkiverse.modulith.events.deployment.guard.EmailNotice;
import io.quarkiverse.modulith.events.deployment.guard.Invoiced;
import io.quarkiverse.modulith.events.deployment.guard.RecordingSerializer;
import io.quarkiverse.modulith.events.deployment.guard.Trap;
import io.quarkiverse.modulith.events.deployment.guard.TrapProbe;
import io.quarkiverse.modulith.events.deployment.guard.Unlistened;
import io.quarkiverse.modulith.events.deployment.guard.UrgentEmailNotice;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * The default: stored event types are restricted to what the listeners of the application take.
 */
public class RestrictedEventTypesTest {

    static final UUID PUBLICATION = new UUID(0, 42);
    static final Instant T0 = Instant.parse("2026-01-01T10:00:00Z");

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addPackage(Invoiced.class.getPackage()))
            .overrideConfigKey("quarkus.modulith.base-package", Invoiced.class.getPackageName())
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false");

    @Test
    void loadsListenedTypesTheirSubtypesAndImplementationsOfAListenedInterface() {
        // act
        Class<?> listened = EventTypes.load(PUBLICATION, Invoiced.class.getName());
        Class<?> implementation = EventTypes.load(PUBLICATION, EmailNotice.class.getName());
        Class<?> subtype = EventTypes.load(PUBLICATION, UrgentEmailNotice.class.getName());

        // assert
        assertThat(listened).isEqualTo(Invoiced.class);
        assertThat(implementation).isEqualTo(EmailNotice.class);
        assertThat(subtype).isEqualTo(UrgentEmailNotice.class);
    }

    @ParameterizedTest
    @ValueSource(strings = { "io.quarkiverse.modulith.events.deployment.guard.Unlistened", "java.lang.ProcessBuilder",
            "[Lio.quarkiverse.modulith.events.deployment.guard.Notice;" })
    void rejectsTypesNoListenerTakes(String stored) {
        // act & assert
        assertThatThrownBy(() -> EventTypes.load(PUBLICATION, stored))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Cannot read event publication " + PUBLICATION + " of type " + stored
                        + ": no listener of this application takes this type");
    }

    @Test
    void rejectsATypeWithoutInitializingIt() {
        // arrange
        String type = Trap.class.getName();

        // act & assert
        assertThatThrownBy(() -> EventTypes.load(PUBLICATION, type)).isInstanceOf(IllegalStateException.class)
                .hasMessage("Cannot read event publication " + PUBLICATION + " of type " + type
                        + ": no listener of this application takes this type");
        assertThat(TrapProbe.INITIALIZED).isFalse();
    }

    @Test
    void stillReportsAMissingType() {
        // act & assert
        assertThatThrownBy(() -> EventTypes.load(PUBLICATION, "com.acme.Removed"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Cannot read event publication " + PUBLICATION + " of type com.acme.Removed")
                .hasCauseInstanceOf(ClassNotFoundException.class);
    }

    @Test
    void aRejectedPublicationNeverReachesTheSerializerAndKeepsItsMetadataReadable() {
        // arrange
        RecordingSerializer serializer = new RecordingSerializer();
        StoredPublication publication = new StoredPublication(PUBLICATION, Unlistened.class.getName(), "{\"id\":\"u-1\"}",
                serializer, PublicationTargetIdentifier.of("guard.on-invoiced"), T0, Optional.of(T0.plusSeconds(1)),
                Status.COMPLETED, 1, Optional.empty());

        // act & assert
        assertThatThrownBy(publication::getEvent).isInstanceOf(IllegalStateException.class)
                .hasMessage("Cannot read event publication " + PUBLICATION + " of type " + Unlistened.class.getName()
                        + ": no listener of this application takes this type");
        assertThat(serializer.reads).hasValue(0);
        assertThat(publication.getEventType()).isEqualTo(Unlistened.class.getName());
        assertThat(publication.getListenerId()).isEqualTo("guard.on-invoiced");
        assertThat(publication.getCompletionDate()).hasValue(T0.plusSeconds(1));
    }

    @Test
    void readsAStoredPublicationOfAListenedType() {
        // arrange
        RecordingSerializer serializer = new RecordingSerializer();
        StoredPublication publication = new StoredPublication(PUBLICATION, Invoiced.class.getName(), "i-1", serializer,
                PublicationTargetIdentifier.of("guard.on-invoiced"), T0, Optional.empty(), Status.PUBLISHED, 0,
                Optional.empty());

        // act
        Object event = publication.getEvent();

        // assert
        assertThat(event).isEqualTo(new Invoiced("i-1"));
        assertThat(serializer.reads).hasValue(1);
    }
}
