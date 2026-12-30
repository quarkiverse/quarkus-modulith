package io.quarkiverse.modulith.deployment.moduletest;

import java.util.List;
import java.util.Optional;

import io.quarkiverse.modulith.testing.BootstrapDependencies;

public record FixedModuleTestConfig(Optional<String> module, BootstrapMode bootstrapMode,
        Optional<List<String>> extraModules, boolean verifyAutomatically, BootstrapDependencies bootstrapDependencies,
        boolean restrictEntities)
        implements
            ModuleTestConfig {

    public FixedModuleTestConfig(Optional<String> module, BootstrapMode bootstrapMode,
            Optional<List<String>> extraModules, boolean verifyAutomatically) {
        this(module, bootstrapMode, extraModules, verifyAutomatically, BootstrapDependencies.ALL, false);
    }

    @Override
    public boolean skipOptimizations() {
        return false;
    }

    @Override
    public Optional<String> onNoChanges() {
        return Optional.empty();
    }

    @Override
    public Optional<String> fileModificationDetector() {
        return Optional.empty();
    }

    @Override
    public Optional<String> referenceCommit() {
        return Optional.empty();
    }
}
