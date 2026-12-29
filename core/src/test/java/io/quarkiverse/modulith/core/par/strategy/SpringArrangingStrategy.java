package io.quarkiverse.modulith.core.par.strategy;

import java.util.List;
import java.util.stream.Stream;

import org.springframework.modulith.core.ApplicationModuleDetectionStrategy;
import org.springframework.modulith.core.ApplicationModuleInformation;
import org.springframework.modulith.core.JavaPackage;
import org.springframework.modulith.core.NamedInterface;
import org.springframework.modulith.core.NamedInterfaces;

/**
 * Every direct sub-package is a module whose types named {@code …Api} form the named interface {@code api}, for
 * Spring Modulith.
 */
public class SpringArrangingStrategy implements ApplicationModuleDetectionStrategy {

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
