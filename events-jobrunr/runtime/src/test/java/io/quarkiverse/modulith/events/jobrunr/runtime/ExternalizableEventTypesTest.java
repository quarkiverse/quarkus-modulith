package io.quarkiverse.modulith.events.jobrunr.runtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

import io.quarkiverse.modulith.events.jobrunr.runtime.types.Initialization;
import io.quarkiverse.modulith.events.jobrunr.runtime.types.ParcelShipped;
import io.quarkiverse.modulith.events.jobrunr.runtime.types.Shipment;

class ExternalizableEventTypesTest {

    private static final String GADGET = "io.quarkiverse.modulith.events.jobrunr.runtime.types.Gadget";

    @Test
    void loadsAnAllowedType() throws ClassNotFoundException {
        // arrange
        ExternalizableEventTypes types = new ExternalizableEventTypes(List.of(ParcelShipped.class.getName()));

        // act
        Class<?> type = types.load(ParcelShipped.class.getName());

        // assert
        assertThat(type).isEqualTo(ParcelShipped.class);
    }

    @Test
    void loadsASubtypeOfAnAllowedType() throws ClassNotFoundException {
        // arrange
        ExternalizableEventTypes types = new ExternalizableEventTypes(
                List.of("com.example.Removed", Shipment.class.getName()));

        // act
        Class<?> type = types.load(ParcelShipped.class.getName());

        // assert
        assertThat(type).isEqualTo(ParcelShipped.class);
    }

    @Test
    void rejectsAnyOtherTypeWithoutInitializingIt() {
        // arrange
        ExternalizableEventTypes types = new ExternalizableEventTypes(
                List.of("com.example.Removed", Shipment.class.getName()));

        // act & assert
        assertThatThrownBy(() -> types.load(GADGET)).isInstanceOf(IllegalStateException.class)
                .hasMessage("The job names the event type " + GADGET + ", which is neither an event type this"
                        + " application externalizes nor a subtype of one, so the event was not read: delete the job"
                        + " in the JobRunr dashboard");

        // assert
        assertThat(Initialization.initialized()).doesNotContain(GADGET);
    }

    @Test
    void rejectsEveryTypeWhenNoneIsAllowed() {
        // arrange
        ExternalizableEventTypes types = new ExternalizableEventTypes(List.of());

        // act & assert
        assertThatThrownBy(() -> types.load(ParcelShipped.class.getName())).isInstanceOf(IllegalStateException.class)
                .hasMessageStartingWith("The job names the event type " + ParcelShipped.class.getName());
    }

    @Test
    void rejectsAJobWithoutEventType() {
        // arrange
        ExternalizableEventTypes types = new ExternalizableEventTypes(List.of(Object.class.getName()));

        // act & assert
        assertThatThrownBy(() -> types.load(null)).isInstanceOf(IllegalStateException.class)
                .hasMessage("The job names no event type, so the event was not read: delete the job in the JobRunr"
                        + " dashboard");
    }

    @Test
    void reportsATypeThatDoesNotExist() {
        // arrange
        ExternalizableEventTypes types = new ExternalizableEventTypes(List.of(Object.class.getName()));

        // act & assert
        assertThatThrownBy(() -> types.load("com.example.Gone")).isInstanceOf(ClassNotFoundException.class)
                .hasMessage("com.example.Gone");
    }

    @Test
    void loadsAnyTypeWhenEveryTypeIsAllowed() throws ClassNotFoundException {
        // arrange
        ExternalizableEventTypes types = new ExternalizableEventTypes(List.of(Object.class.getName()));

        // act
        Class<?> type = types.load(String.class.getName());

        // assert
        assertThat(type).isEqualTo(String.class);
    }
}
