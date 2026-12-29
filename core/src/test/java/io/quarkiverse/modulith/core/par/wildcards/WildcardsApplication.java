package io.quarkiverse.modulith.core.par.wildcards;

import org.springframework.modulith.Modulithic;

/**
 * Modules that declare their allowed dependencies with {@code module::*} and {@code module::**}.
 */
@Modulithic(sharedModules = "kernel")
public class WildcardsApplication {
}
