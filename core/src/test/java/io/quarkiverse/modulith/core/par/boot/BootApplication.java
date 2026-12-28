package io.quarkiverse.modulith.core.par.boot;

import org.springframework.modulith.Modulith;

/**
 * Spring Modulith's {@code @Modulith}, whose attributes Spring reads through {@code @AliasFor} to {@code @Modulithic}.
 */
@Modulith(systemName = "Boot Shop", sharedModules = "kernel", additionalPackages = "io.quarkiverse.modulith.core.parextra")
public class BootApplication {
}
