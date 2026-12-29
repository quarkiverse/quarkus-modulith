package io.quarkiverse.modulith.flyway.runtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class FlywayModulesTest {

    @Test
    void keepsTheModuleList() {
        // arrange
        List<String> identifiers = new ArrayList<>(List.of("shipping", "billing"));
        List<String> all = new ArrayList<>(List.of("shipping", "billing", "legacy"));

        // act
        FlywayModules modules = new FlywayModules(identifiers, all);
        identifiers.add("audit");
        all.add("audit");

        // assert
        assertThat(modules.identifiers()).containsExactly("shipping", "billing");
        assertThat(modules.all()).containsExactly("shipping", "billing", "legacy");
    }

    @Test
    void cannotBeModified() {
        // arrange
        FlywayModules modules = new FlywayModules(List.of("shipping"), List.of("shipping"));

        // act & assert
        assertThatThrownBy(() -> modules.identifiers().add("audit")).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> modules.all().add("audit")).isInstanceOf(UnsupportedOperationException.class);
    }
}
