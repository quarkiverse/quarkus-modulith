package io.quarkiverse.modulith.deployment.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import jakarta.inject.Inject;

import org.jboss.shrinkwrap.api.asset.EmptyAsset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.core.ApplicationModule;
import io.quarkiverse.modulith.core.ApplicationModuleDependency;
import io.quarkiverse.modulith.core.ApplicationModules;
import io.quarkiverse.modulith.core.DependencyType;
import io.quarkiverse.modulith.core.JavaType;
import io.quarkiverse.modulith.core.ModelData.ViolationData;
import io.quarkiverse.modulith.core.Violation;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * The modules of an application spread across two application archives: the root archive holds {@code order}, an
 * indexed dependency holds {@code library}.
 */
public class MultiArchiveModelTest {

    static final String ARCHIVES = "io.quarkiverse.modulith.deployment.fixtures.model.archives";

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addPackages(true, ARCHIVES + ".order"))
            .withAdditionalDependency(jar -> jar.addPackages(true, ARCHIVES + ".library")
                    .addAsManifestResource(EmptyAsset.INSTANCE, "beans.xml"))
            .overrideConfigKey("quarkus.modulith.base-package", ARCHIVES)
            .overrideConfigKey("quarkus.modulith.verification.mode", "warn")
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false");

    @Inject
    ApplicationModules modules;

    @Test
    void detectsTheModulesOfEveryApplicationArchive() {
        // act
        var names = modules.stream().map(ApplicationModule::getName).toList();

        // assert
        assertThat(names).containsExactly("library", "order");
        assertThat(modules.getModuleByName("library").orElseThrow().getNamedInterfaceDetails().getUnnamedInterface())
                .extracting(JavaType::getName).containsExactly(ARCHIVES + ".library.Library");
        assertThat(modules.getModuleByName("library").orElseThrow().getInternalTypes()).extracting(JavaType::getName)
                .containsExactly(ARCHIVES + ".library.internal.Shelf");
    }

    @Test
    void resolvesDependenciesAcrossArchives() {
        // act
        var dependencies = modules.getModuleByName("order").orElseThrow().getDirectDependencies(modules);

        // assert
        assertThat(dependencies.stream()).extracting(it -> it.getTargetModule().getName(),
                ApplicationModuleDependency::getTargetType, ApplicationModuleDependency::getDependencyType)
                .containsExactlyInAnyOrder(
                        tuple("library", ARCHIVES + ".library.Library",
                                DependencyType.DEFAULT),
                        tuple("library", ARCHIVES + ".library.internal.Shelf",
                                DependencyType.DEFAULT));
        assertThat(modules.getModuleByName("library").orElseThrow().getDirectDependencies(modules).isEmpty()).isTrue();
    }

    @Test
    void reportsViolationsAcrossArchives() {
        // act
        var recorded = modules.getModelData().violations();

        // assert
        assertThat(recorded).extracting(ViolationData::kind, ViolationData::module, ViolationData::message)
                .containsExactly(tuple(Violation.Kind.NON_EXPOSED_TYPE.name(), "order",
                        "Module 'order' depends on non-exposed type " + ARCHIVES
                                + ".library.internal.Shelf within module 'library'!" + System.lineSeparator() + "Field <"
                                + ARCHIVES + ".order.Order.shelf> has type <" + ARCHIVES
                                + ".library.internal.Shelf> in (Order.java:0)"));
    }
}
