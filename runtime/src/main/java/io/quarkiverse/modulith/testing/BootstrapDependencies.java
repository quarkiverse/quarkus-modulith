package io.quarkiverse.modulith.testing;

/**
 * Which dependencies of the module under test the bootstrap modes {@code DIRECT_DEPENDENCIES} and
 * {@code ALL_DEPENDENCIES} of a module test follow, {@code quarkus.modulith.test.bootstrap-dependencies}.
 */
public enum BootstrapDependencies {

    /**
     * Every module the module under test refers to, whatever the kind of the reference: injected beans, listened
     * events, entities and other types.
     */
    ALL,

    /**
     * Only the modules whose beans the beans of the module under test inject, as Spring Modulith does. A module whose
     * events the module under test only listens to is not started.
     */
    COMPONENTS
}
