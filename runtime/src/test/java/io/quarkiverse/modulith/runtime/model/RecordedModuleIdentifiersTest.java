package io.quarkiverse.modulith.runtime.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import io.quarkiverse.modulith.core.ApplicationModuleIdentifier;
import io.quarkiverse.modulith.core.ApplicationModuleIdentifiers;

class RecordedModuleIdentifiersTest {

    @Test
    void keepsTheRecordedOrder() {
        // act
        ApplicationModuleIdentifiers identifiers = RecordedModuleIdentifiers.of(List.of("order", "catalog", "inventory"));

        // assert
        assertThat(identifiers).containsExactly(ApplicationModuleIdentifier.of("order"),
                ApplicationModuleIdentifier.of("catalog"), ApplicationModuleIdentifier.of("inventory"));
        assertThat(identifiers.stream()).hasSize(3);
    }

    @Test
    void isEmptyWithoutModules() {
        // act
        ApplicationModuleIdentifiers identifiers = RecordedModuleIdentifiers.of(List.of());

        // assert
        assertThat(identifiers).isEmpty();
    }
}
