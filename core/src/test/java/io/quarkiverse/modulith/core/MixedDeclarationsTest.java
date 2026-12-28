package io.quarkiverse.modulith.core;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import io.quarkiverse.modulith.core.fixtures.mixed.MixedApplication;
import io.quarkiverse.modulith.core.fixtures.springonly.SpringOnlyApplication;

/**
 * Spring Modulith's annotations and the deprecated Quarkus Modulith ones mixed in one application build the model the
 * same application declared with Spring Modulith's annotations only builds. Turning Spring Modulith's annotations off
 * drops only those.
 */
class MixedDeclarationsTest {

    static final String SPRING_ANNOTATIONS = "quarkus.modulith.spring-annotations.enabled";

    @AfterEach
    void clearProperties() {
        System.clearProperty(SPRING_ANNOTATIONS);
    }

    @ParameterizedTest
    @ValueSource(classes = { MixedApplication.class, SpringOnlyApplication.class })
    void readsBothKindsOfDeclarationsAlike(Class<?> application) {
        // act
        ApplicationModules modules = ApplicationModules.of(application, ClassLocations.TESTS);

        // assert
        assertThat(modules.getSystemName()).isEqualTo("Warehouse");
        assertThat(modules.stream().map(it -> it.getName() + " | " + it.getDisplayName() + " | " + it.isOpen()))
                .containsExactlyInAnyOrder("common | Common | false", "inventory | Stock keeping | false",
                        "order | Order | false");
        assertThat(modules.getSharedModules()).extracting(ApplicationModule::getName).containsExactly("common");
        assertThat(modules.getModuleByName("order").map(ApplicationModule::getAllowedDependencies))
                .contains(Optional.of(List.of("inventory::api")));
        assertThat(modules.getModuleByName("inventory").map(ApplicationModule::getNamedInterfaces))
                .contains(Set.of("api"));
        assertThat(modules.getModuleByName("inventory").orElseThrow().getNamedInterfaceDetails().stream()
                .filter(it -> it.getName().equals("api"))
                .flatMap(it -> it.asJavaTypes().map(JavaType::getName)))
                .containsExactly(application.getPackageName() + ".inventory.api.Stock");
        assertThat(modules.getModuleByName("order").orElseThrow().getDirectDependencies(modules).uniqueModules())
                .extracting(ApplicationModule::getName).containsExactlyInAnyOrder("common", "inventory");
        assertThat(modules.detectViolations().getMessages()).isEmpty();
    }

    static Stream<Arguments> turnedOff() {
        return Stream.of(
                Arguments.of(MixedApplication.class, "Stock keeping", Set.of("api"), List.of()),
                Arguments.of(SpringOnlyApplication.class, "Inventory", Set.of(), List.of("Module 'order' depends on"
                        + " non-exposed type " + SpringOnlyApplication.class.getPackageName()
                        + ".inventory.api.Stock within module 'inventory'!")));
    }

    @ParameterizedTest
    @MethodSource("turnedOff")
    void ignoresOnlySpringModulithsAnnotationsWhenTheyAreTurnedOff(Class<?> application, String inventoryName,
            Set<String> inventoryInterfaces, List<String> violations) {
        // arrange
        System.setProperty(SPRING_ANNOTATIONS, "false");

        // act
        ApplicationModules modules = ApplicationModules.of(application, ClassLocations.TESTS);

        // assert
        assertThat(modules.getSystemName()).isEmpty();
        assertThat(modules.stream().map(it -> it.getName() + " | " + it.getDisplayName() + " | " + it.isOpen()))
                .containsExactlyInAnyOrder("common | Common | false", "inventory | " + inventoryName + " | false",
                        "order | Order | false");
        assertThat(modules.getSharedModules()).isEmpty();
        assertThat(modules.getModuleByName("order").map(ApplicationModule::getAllowedDependencies))
                .contains(Optional.empty());
        assertThat(modules.getModuleByName("inventory").map(ApplicationModule::getNamedInterfaces))
                .contains(inventoryInterfaces);
        assertThat(modules.detectViolations().getMessages().stream().map(it -> it.lines().findFirst().orElseThrow()))
                .containsExactlyElementsOf(violations);
    }
}
