package io.quarkiverse.modulith.deployment.moduletest;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.eclipse.microprofile.config.spi.ConfigSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.smallrye.config.PropertiesConfigSource;

class EntityPackagesTest {

    private static final List<String> CONFIGURED = List.of("com.acme.catalog", "com.acme.shared");
    private static final ConfigSource PROFILE = new PropertiesConfigSource(
            Map.of("quarkus.hibernate-orm.packages", "com.acme.catalog,com.acme.shared",
                    "quarkus.hibernate-orm.schema-management.strategy", "drop-and-create"),
            "profile", 400);

    @Test
    void findsNothingWhenOnlyTheProfileSetsThePackages() {
        // arrange
        ConfigSource same = new PropertiesConfigSource(
                Map.of("quarkus.hibernate-orm.packages", "com.acme.catalog, com.acme.shared"), "copy", 100);
        ConfigSource blank = new PropertiesConfigSource(Map.of("%test.quarkus.hibernate-orm.packages", " "), "blank", 90);

        // act
        EntityPackages packages = EntityPackages.of(List.of(PROFILE, same, blank), List.of("test"), CONFIGURED);

        // assert
        assertThat(packages.hidden()).isEmpty();
        assertThat(packages.configured()).isEqualTo(CONFIGURED);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "quarkus.hibernate-orm.packages|quarkus.hibernate-orm.packages (PropertiesConfigSource[source=application.yaml])",
            "%test.quarkus.hibernate-orm.packages|%test.quarkus.hibernate-orm.packages (PropertiesConfigSource[source=application.yaml])",
            "%ci.quarkus.hibernate-orm.packages|%ci.quarkus.hibernate-orm.packages (PropertiesConfigSource[source=application.yaml])",
            "quarkus.hibernate-orm.\"users\".packages|quarkus.hibernate-orm.\"users\".packages (PropertiesConfigSource[source=application.yaml])",
            "%test.quarkus.hibernate-orm.\"users\".datasource|"
                    + "%test.quarkus.hibernate-orm.\"users\".datasource (PropertiesConfigSource[source=application.yaml])" })
    void findsTheSettingsOfTheApplicationThatThePackagesOfTheProfileHide(String property, String hidden) {
        // arrange
        ConfigSource application = new PropertiesConfigSource(Map.of(property, "com.acme"), "application.yaml", 255);

        // act
        EntityPackages packages = EntityPackages.of(List.of(PROFILE, application), List.of("ci", "test"), CONFIGURED);

        // assert
        assertThat(packages.hidden()).containsExactly(hidden);
    }

    @ParameterizedTest
    @CsvSource({ "%prod.quarkus.hibernate-orm.packages", "%prod.quarkus.hibernate-orm.\"users\".packages",
            "quarkus.hibernate-orm.database.generation" })
    void leavesOutTheSettingsOfOtherProfilesAndOfTheDefaultPersistenceUnit(String property) {
        // arrange
        ConfigSource application = new PropertiesConfigSource(Map.of(property, "com.acme"), "application.yaml", 255);

        // act
        EntityPackages packages = EntityPackages.of(List.of(PROFILE, application), List.of("test"), CONFIGURED);

        // assert
        assertThat(packages.hidden()).isEmpty();
    }

    @Test
    void namesEachHiddenSettingOnce() {
        // arrange
        ConfigSource application = new PropertiesConfigSource(
                Map.of("quarkus.hibernate-orm.packages", "com.acme",
                        "quarkus.hibernate-orm.\"users\".packages", "com.acme.users",
                        "quarkus.hibernate-orm.\"audit\".packages", "com.acme.audit"),
                "application.properties", 250);

        // act
        EntityPackages packages = EntityPackages.of(List.of(application, application), List.of(), CONFIGURED);

        // assert
        assertThat(packages.hidden()).containsExactly(
                "quarkus.hibernate-orm.packages (PropertiesConfigSource[source=application.properties])",
                "quarkus.hibernate-orm.\"audit\".packages (PropertiesConfigSource[source=application.properties])",
                "quarkus.hibernate-orm.\"users\".packages (PropertiesConfigSource[source=application.properties])");
    }
}
