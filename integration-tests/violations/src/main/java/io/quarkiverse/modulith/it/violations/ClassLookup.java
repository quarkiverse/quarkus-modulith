package io.quarkiverse.modulith.it.violations;

/**
 * Loads one class by a constant name.
 */
@FunctionalInterface
interface ClassLookup {

    Class<?> load() throws ClassNotFoundException;
}
