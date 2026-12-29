package io.quarkiverse.modulith.test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

class ApplicationModuleTestProfileTest {

    @Test
    void takesTheSettingsOfTheAnnotation() {
        // act
        Map<String, String> config = new AnnotatedProfile().getConfigOverrides();

        // assert
        assertThat(config).containsExactlyInAnyOrderEntriesOf(Map.of(
                "quarkus.modulith.test.module", "order",
                "quarkus.modulith.test.bootstrap-mode", "direct-dependencies",
                "quarkus.modulith.test.verify-automatically", "false",
                "quarkus.modulith.test.extra-modules", "billing,audit"));
    }

    @Test
    void modeWinsOverValueAndKeepsAdditionalConfig() {
        // act
        Map<String, String> config = new ModeProfile().getConfigOverrides();

        // assert
        assertThat(config).containsExactlyInAnyOrderEntriesOf(Map.of(
                "quarkus.modulith.test.module", "io.quarkiverse.modulith.test",
                "quarkus.modulith.test.bootstrap-mode", "all-dependencies",
                "quarkus.modulith.test.verify-automatically", "true",
                "quarkus.log.level", "DEBUG"));
    }

    @Test
    void defaultsWithoutAnnotation() {
        // act
        Map<String, String> config = new PlainProfile().getConfigOverrides();

        // assert
        assertThat(config).containsExactlyInAnyOrderEntriesOf(Map.of(
                "quarkus.modulith.test.module", "io.quarkiverse.modulith.test",
                "quarkus.modulith.test.bootstrap-mode", "standalone",
                "quarkus.modulith.test.verify-automatically", "true"));
    }

    @Test
    void ignoresAnUnannotatedDeclaringClass() {
        // arrange
        ApplicationModuleTestProfile profile = new ApplicationModuleTestProfile() {
        };

        // act
        Map<String, String> config = profile.getConfigOverrides();

        // assert
        assertThat(config).containsExactlyInAnyOrderEntriesOf(Map.of(
                "quarkus.modulith.test.module", "io.quarkiverse.modulith.test",
                "quarkus.modulith.test.bootstrap-mode", "standalone",
                "quarkus.modulith.test.verify-automatically", "true"));
    }

    @Test
    void takesTheSettingsOfAnEnclosingClassAtAnyDepth() {
        // arrange
        Map<String, String> expected = Map.of(
                "quarkus.modulith.test.module", "order",
                "quarkus.modulith.test.bootstrap-mode", "all-dependencies",
                "quarkus.modulith.test.verify-automatically", "true",
                "quarkus.modulith.test.extra-modules", "audit");

        // act
        Map<String, String> nested = new NestedProfiles.Inner.Profile().getConfigOverrides();
        Map<String, String> deeplyNested = new NestedProfiles.Inner.Innermost.Profile().getConfigOverrides();

        // assert
        assertThat(nested).containsExactlyInAnyOrderEntriesOf(expected);
        assertThat(deeplyNested).containsExactlyInAnyOrderEntriesOf(expected);
    }

    @Test
    void theClosestAnnotatedEnclosingClassWins() {
        // act
        Map<String, String> config = new NestedProfiles.Inner.Annotated.Profile().getConfigOverrides();

        // assert
        assertThat(config).containsExactlyInAnyOrderEntriesOf(Map.of(
                "quarkus.modulith.test.module", "billing",
                "quarkus.modulith.test.bootstrap-mode", "direct-dependencies",
                "quarkus.modulith.test.verify-automatically", "true"));
    }

    @Test
    void restrictsTheEntitiesToTheComputedPackages() {
        // arrange
        ApplicationModuleTestProfile profile = new RestrictedProfile() {

            @Override
            Optional<List<String>> entityPackages(Map<String, String> config) {
                return Optional.of(List.of("com.acme.order", "com.acme.shared"));
            }
        };

        // act
        Map<String, String> config = profile.getConfigOverrides();

        // assert
        assertThat(config).containsExactlyInAnyOrderEntriesOf(Map.of(
                "quarkus.modulith.test.module", "io.quarkiverse.modulith.test",
                "quarkus.modulith.test.bootstrap-mode", "standalone",
                "quarkus.modulith.test.verify-automatically", "true",
                "quarkus.hibernate-orm.packages", "com.acme.order,com.acme.shared",
                "quarkus.modulith.test.restrict-entities", "true"));
    }

    @Test
    void keepsTheEntitiesOfAllModulesWithoutHibernateOrm() {
        // act
        Map<String, String> config = new RestrictedProfile().getConfigOverrides();

        // assert
        assertThat(config).containsExactlyInAnyOrderEntriesOf(Map.of(
                "quarkus.modulith.test.module", "io.quarkiverse.modulith.test",
                "quarkus.modulith.test.bootstrap-mode", "standalone",
                "quarkus.modulith.test.verify-automatically", "true",
                "quarkus.modulith.test.restrict-entities", "false"));
    }

    @Test
    void theProfileCanTurnTheRestrictionOfTheAnnotationOff() {
        // arrange
        ApplicationModuleTestProfile profile = new RestrictedProfile() {

            @Override
            protected boolean restrictEntities() {
                return false;
            }

            @Override
            Optional<List<String>> entityPackages(Map<String, String> config) {
                return Optional.of(List.of("com.acme.order"));
            }
        };

        // act
        Map<String, String> config = profile.getConfigOverrides();

        // assert
        assertThat(config).doesNotContainKeys("quarkus.hibernate-orm.packages",
                "quarkus.modulith.test.restrict-entities");
    }

    @Test
    void rejectsAdditionalEntityPackagesThatAreNull() {
        // arrange
        ApplicationModuleTestProfile profile = new RestrictedProfile() {

            @Override
            protected List<String> additionalEntityPackages() {
                return null;
            }
        };

        // act
        Throwable failure = catchThrowable(profile::getConfigOverrides);

        // assert
        assertThat(failure).isInstanceOf(NullPointerException.class)
                .hasMessage("additionalEntityPackages() must not return null!");
    }
}
