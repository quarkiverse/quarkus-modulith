package io.quarkiverse.modulith.deployment.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.core.AllowedDependency;
import io.quarkiverse.modulith.core.ApplicationModule;
import io.quarkiverse.modulith.core.ApplicationModules;
import io.quarkiverse.modulith.core.JavaType;
import io.quarkiverse.modulith.core.ModelData.ViolationData;
import io.quarkiverse.modulith.core.NamedInterface;
import io.quarkiverse.modulith.core.Violation;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * A detection strategy that overrides {@code detectNamedInterfaces}: the interfaces it arranges reach the model the
 * build records, and the rules use them.
 */
public class ArrangedNamedInterfacesConfigTest {

    static final String ARRANGED = "io.quarkiverse.modulith.deployment.fixtures.model.arranged";

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addPackages(true, ARRANGED).addClass(ArrangingStrategy.class))
            .overrideConfigKey("quarkus.modulith.base-package", ARRANGED)
            .overrideConfigKey("quarkus.modulith.detection-strategy", ArrangingStrategy.class.getName())
            .overrideConfigKey("quarkus.modulith.verification.mode", "warn")
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false");

    @Inject
    ApplicationModules modules;

    @Test
    void recordsTheNamedInterfacesTheStrategyArranges() {
        // act
        ApplicationModule catalog = modules.getModuleByName("catalog").orElseThrow();

        // assert
        assertThat(modules.stream().map(ApplicationModule::getName)).containsExactly("catalog", "client");
        assertThat(catalog.getNamedInterfaces()).containsExactly("api");
        assertThat(catalog.getNamedInterfaceDetails().getByName("api").orElseThrow()).extracting(JavaType::getName)
                .containsExactly(ARRANGED + ".catalog.web.CatalogApi");
        assertThat(catalog.getNamedInterfaceDetails().getUnnamedInterface()).extracting(JavaType::getName)
                .containsExactly(ARRANGED + ".catalog.Catalog");
        assertThat(modules.getModuleByName("client").orElseThrow().getNamedInterfaceDetails().getByName("api"))
                .hasValueSatisfying(it -> assertThat(it).isEmpty());
    }

    @Test
    void resolvesAllowedDependenciesToTheArrangedInterfaces() {
        // act
        var allowed = modules.getModuleByName("client").orElseThrow().getAllowedDependencies(modules);

        // assert
        assertThat(allowed).extracting(AllowedDependency::toString).containsExactly("catalog :: api");
        assertThat(allowed).extracting(it -> it.getTargetNamedInterface().map(NamedInterface::getName).orElseThrow())
                .containsExactly("api");
    }

    @Test
    void verifiesTheRulesAgainstTheArrangedInterfaces() {
        // act
        var recorded = modules.getModelData().violations();

        // assert
        assertThat(recorded).extracting(ViolationData::kind, ViolationData::message).containsExactlyInAnyOrder(
                tuple(Violation.Kind.DEPENDENCY_NOT_ALLOWED.name(),
                        "Module 'client' depends on module 'catalog' via " + ARRANGED + ".client.Client -> " + ARRANGED
                                + ".catalog.Catalog. Allowed targets: catalog :: api."),
                tuple(Violation.Kind.NON_EXPOSED_TYPE.name(),
                        "Module 'client' depends on non-exposed type " + ARRANGED
                                + ".catalog.web.WebSupport within module 'catalog'!" + System.lineSeparator() + "Field <"
                                + ARRANGED + ".client.Client.support> has type <" + ARRANGED
                                + ".catalog.web.WebSupport> in (Client.java:0)"));
    }
}
