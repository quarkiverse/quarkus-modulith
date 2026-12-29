package io.quarkiverse.modulith.core.par.strategy;

import java.util.List;
import java.util.stream.Stream;

import io.quarkiverse.modulith.core.ApplicationModuleDetectionStrategy;
import io.quarkiverse.modulith.core.ApplicationModuleInformation;
import io.quarkiverse.modulith.core.JavaPackage;
import io.quarkiverse.modulith.core.NamedInterface;
import io.quarkiverse.modulith.core.NamedInterfaces;

/**
 * Every direct sub-package is a module whose types named {@code …Api} form the named interface {@code api}, for
 * Quarkus Modulith.
 */
public class QuarkusArrangingStrategy implements ApplicationModuleDetectionStrategy {

    @Override
    public Stream<JavaPackage> getModuleBasePackages(JavaPackage rootPackage) {
        return rootPackage.getDirectSubPackages().stream();
    }

    @Override
    public NamedInterfaces detectNamedInterfaces(JavaPackage basePackage, ApplicationModuleInformation information) {
        return NamedInterfaces.of(List.of(NamedInterface.unnamed(basePackage)))
                .and(NamedInterface.of("api", basePackage, it -> it.getSimpleName().endsWith("Api")));
    }
}
