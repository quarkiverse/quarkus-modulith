package io.quarkiverse.modulith.it.eventsjsonb.orders;

/**
 * A nested value object with a value object of its own.
 */
public record Customer(String name, Address address) {
}
