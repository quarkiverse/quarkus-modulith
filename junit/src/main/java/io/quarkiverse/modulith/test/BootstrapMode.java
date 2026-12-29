package io.quarkiverse.modulith.test;

import io.quarkiverse.modulith.core.DependencyDepth;

/**
 * Which modules a module test starts besides the module under test. Shared modules declared with
 * {@code @Modulith(sharedModules = ...)} are always started.
 */
public enum BootstrapMode {

    /**
     * Only the module under test.
     */
    STANDALONE("standalone", DependencyDepth.NONE),

    /**
     * The module under test and the modules it depends on directly.
     */
    DIRECT_DEPENDENCIES("direct-dependencies", DependencyDepth.IMMEDIATE),

    /**
     * The module under test and all the modules it depends on, transitively.
     */
    ALL_DEPENDENCIES("all-dependencies", DependencyDepth.ALL);

    private final String configValue;
    private final DependencyDepth depth;

    BootstrapMode(String configValue, DependencyDepth depth) {
        this.configValue = configValue;
        this.depth = depth;
    }

    /**
     * @return how far the mode follows the dependencies of the module under test
     */
    public DependencyDepth getDepth() {
        return depth;
    }

    String configValue() {
        return configValue;
    }
}
