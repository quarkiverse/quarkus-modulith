package io.quarkiverse.modulith.events.runtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.chrono.ChronoLocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class EventTypeGuardTest {

    static final UUID PUBLICATION = new UUID(0, 42);

    static EventTypeGuard guard(boolean restricted, Set<String> listened, String... additional) {
        return new EventTypeGuard(new ListenedEventTypes(listened),
                new FakeSerializationConfig(restricted, Optional.of(List.of(additional)).filter(names -> !names.isEmpty())));
    }

    @ParameterizedTest
    @ValueSource(classes = { LocalDate.class, ArrayList.class })
    void acceptsAListenedTypeAndTheSubtypesOfAListenedInterface(Class<?> stored) {
        // arrange
        EventTypeGuard guard = guard(true, Set.of(LocalDate.class.getName(), List.class.getName()));

        // act & assert
        assertThatCode(() -> guard.check(PUBLICATION, stored)).doesNotThrowAnyException();
    }

    @Test
    void acceptsEveryTypeForAListenerOfObject() {
        // arrange
        EventTypeGuard guard = guard(true, Set.of(Object.class.getName()));

        // act & assert
        assertThatCode(() -> guard.check(PUBLICATION, ProcessBuilder.class)).doesNotThrowAnyException();
    }

    @Test
    void acceptsEveryTypeForAnAdditionalObject() {
        // arrange
        EventTypeGuard guard = guard(true, Set.of(LocalDate.class.getName()), "java.lang.Object");

        // act & assert
        assertThatCode(() -> guard.check(PUBLICATION, ProcessBuilder.class)).doesNotThrowAnyException();
    }

    @Test
    void rejectsATypeNoListenerTakes() {
        // arrange
        EventTypeGuard guard = guard(true, Set.of(LocalDate.class.getName()));

        // act & assert
        assertThatThrownBy(() -> guard.check(PUBLICATION, ProcessBuilder.class))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Cannot read event publication " + PUBLICATION + " of type java.lang.ProcessBuilder: no"
                        + " listener of this application takes this type")
                .hasNoCause();
    }

    @Test
    void rejectsASupertypeOfAListenedType() {
        // arrange
        EventTypeGuard guard = guard(true, Set.of(LocalDate.class.getName()));

        // act & assert
        assertThatThrownBy(() -> guard.check(PUBLICATION, ChronoLocalDate.class))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Cannot read event publication " + PUBLICATION + " of type "
                        + ChronoLocalDate.class.getName() + ": no listener of this application takes this type");
    }

    @Test
    void rejectsEveryTypeWithoutListeners() {
        // arrange
        EventTypeGuard guard = guard(true, Set.of());

        // act & assert
        assertThatThrownBy(() -> guard.check(PUBLICATION, String.class)).isInstanceOf(IllegalStateException.class)
                .hasMessage("Cannot read event publication " + PUBLICATION
                        + " of type java.lang.String: no listener of this application takes this type");
    }

    @Test
    void failsEveryReadOfARejectedType() {
        // arrange
        EventTypeGuard guard = guard(true, Set.of(LocalDate.class.getName()));
        UUID other = new UUID(0, 43);

        // act & assert
        assertThatThrownBy(() -> guard.check(PUBLICATION, String.class))
                .hasMessageStartingWith("Cannot read event publication " + PUBLICATION);
        assertThatThrownBy(() -> guard.check(other, String.class))
                .hasMessageStartingWith("Cannot read event publication " + other);
    }

    @Test
    void acceptsAdditionalTypesAndTheirSubtypes() {
        // arrange
        EventTypeGuard guard = guard(true, Set.of(LocalDate.class.getName()), " java.lang.CharSequence ");

        // act & assert
        assertThatCode(() -> guard.check(PUBLICATION, String.class)).doesNotThrowAnyException();
        assertThatThrownBy(() -> guard.check(PUBLICATION, Integer.class)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void acceptsEveryTypeWhenSwitchedOff() {
        // arrange
        EventTypeGuard guard = guard(false, Set.of());

        // act & assert
        assertThatCode(() -> guard.check(PUBLICATION, ProcessBuilder.class)).doesNotThrowAnyException();
    }

    @Test
    void keepsItsOwnCopyOfTheListenedTypes() {
        // arrange
        Set<String> names = new HashSet<>(Set.of(LocalDate.class.getName()));
        ListenedEventTypes listened = new ListenedEventTypes(names);

        // act
        names.add(String.class.getName());

        // assert
        assertThat(listened.names()).containsExactly(LocalDate.class.getName());
    }
}
