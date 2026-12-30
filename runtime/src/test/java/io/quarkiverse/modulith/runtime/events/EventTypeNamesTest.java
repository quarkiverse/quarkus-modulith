package io.quarkiverse.modulith.runtime.events;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.quarkiverse.modulith.events.spi.EventTypeNames;

class EventTypeNamesTest {

    static Stream<Arguments> subtypes() {
        return Stream.of(
                Arguments.of(OrderShipped.class, OrderShipped.class.getName()),
                Arguments.of(OrderShipped.class, Shipped.class.getName()),
                Arguments.of(OrderShipped.class, Tracked.class.getName()),
                Arguments.of(OrderShipped.class, Record.class.getName()),
                Arguments.of(OrderShipped.class, Object.class.getName()),
                Arguments.of(ArrayList.class, "java.util.Collection"),
                Arguments.of(Shipped.class, Object.class.getName()),
                Arguments.of(Integer.class, "int"),
                Arguments.of(Integer.class, Number.class.getName()),
                Arguments.of(Boolean.class, "boolean"),
                Arguments.of(OrderShipped[].class, OrderShipped[].class.getName()),
                Arguments.of(OrderShipped[].class, Shipped[].class.getName()),
                Arguments.of(OrderShipped[].class, Object[].class.getName()),
                Arguments.of(OrderShipped[].class, Object.class.getName()),
                Arguments.of(OrderShipped[].class, Cloneable.class.getName()),
                Arguments.of(OrderShipped[].class, Serializable.class.getName()),
                Arguments.of(OrderShipped[][].class, Shipped[][].class.getName()),
                Arguments.of(OrderShipped[][].class, Object[].class.getName()),
                Arguments.of(Shipped[].class, Object[].class.getName()),
                Arguments.of(int[].class, int[].class.getName()),
                Arguments.of(int[][].class, Object[].class.getName()),
                Arguments.of(int[][].class, int[][].class.getName()));
    }

    static Stream<Arguments> otherTypes() {
        return Stream.of(
                Arguments.of(Unrelated.class, OrderShipped.class.getName()),
                Arguments.of(Unrelated.class, Shipped.class.getName()),
                Arguments.of(Shipped.class, OrderShipped.class.getName()),
                Arguments.of(Unrelated.class, "com.acme.Missing"),
                Arguments.of(Integer.class, "long"),
                Arguments.of(OrderShipped.class, OrderShipped[].class.getName()),
                Arguments.of(OrderShipped[].class, OrderShipped.class.getName()),
                Arguments.of(OrderShipped[].class, Unrelated[].class.getName()),
                Arguments.of(OrderShipped[].class, OrderShipped[][].class.getName()),
                Arguments.of(OrderShipped[].class, int[].class.getName()),
                Arguments.of(OrderShipped[].class, "[L"),
                Arguments.of(int[].class, Object[].class.getName()),
                Arguments.of(int[].class, long[].class.getName()),
                Arguments.of(int[][].class, long[][].class.getName()));
    }

    @ParameterizedTest
    @MethodSource("subtypes")
    void acceptsTheTypeAndItsSubtypes(Class<?> type, String name) {
        // act
        boolean subtype = EventTypeNames.isSubtype(type, name);

        // assert
        assertThat(subtype).isTrue();
    }

    @ParameterizedTest
    @MethodSource("otherTypes")
    void rejectsOtherTypes(Class<?> type, String name) {
        // act
        boolean subtype = EventTypeNames.isSubtype(type, name);

        // assert
        assertThat(subtype).isFalse();
    }

    @Test
    void anEventIsAnInstanceOfItsSupertypesOnly() {
        // arrange
        OrderShipped event = new OrderShipped("o-1");

        // act
        boolean listened = EventTypeNames.isInstance(event, Shipped.class.getName());
        boolean other = EventTypeNames.isInstance(event, Unrelated.class.getName());
        boolean missing = EventTypeNames.isInstance(null, Object.class.getName());

        // assert
        assertThat(listened).isTrue();
        assertThat(other).isFalse();
        assertThat(missing).isFalse();
    }
}
