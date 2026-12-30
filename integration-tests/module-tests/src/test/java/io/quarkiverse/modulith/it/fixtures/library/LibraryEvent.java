package io.quarkiverse.modulith.it.fixtures.library;

/**
 * An event of a library: its package is outside the application's base package.
 */
public record LibraryEvent(String id) {
}
