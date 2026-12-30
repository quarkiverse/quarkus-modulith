package io.quarkiverse.modulith.flyway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.ArrayList;
import java.util.List;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.quarkiverse.modulith.core.ApplicationModuleIdentifier;

class MigrationFilterTest {

    static final ApplicationModuleIdentifier BILLING = ApplicationModuleIdentifier.of("billing");
    static final Flyway FLYWAY = Flyway.configure().load();

    @Test
    void migratesEveryModuleWithTheFilterThatUsesAll() {
        // act
        boolean migrate = MigrationFilter.USE_ALL.shouldMigrate(BILLING, FLYWAY);

        // assert
        assertThat(migrate).isTrue();
    }

    @ParameterizedTest
    @CsvSource({ "true, true, true", "true, false, false", "false, true, false", "false, false, false" })
    void migratesWhenBothFiltersAgree(boolean first, boolean second, boolean expected) {
        // arrange
        MigrationFilter filter = ((MigrationFilter) (module, flyway) -> first).and((module, flyway) -> second);

        // act
        boolean migrate = filter.shouldMigrate(BILLING, FLYWAY);

        // assert
        assertThat(migrate).isEqualTo(expected);
    }

    @Test
    void asksTheSecondFilterOnlyWhenTheFirstAgreesAndHandsBothTheSameArguments() {
        // arrange
        List<Object> seen = new ArrayList<>();
        MigrationFilter recording = (module, flyway) -> {
            seen.add(module);
            seen.add(flyway);
            return true;
        };

        // act
        boolean declined = ((MigrationFilter) (module, flyway) -> false).and(recording).shouldMigrate(BILLING, FLYWAY);
        List<Object> afterDeclined = List.copyOf(seen);
        boolean agreed = recording.and(recording).shouldMigrate(BILLING, FLYWAY);

        // assert
        assertThat(declined).isFalse();
        assertThat(afterDeclined).isEmpty();
        assertThat(agreed).isTrue();
        assertThat(seen).containsExactly(BILLING, FLYWAY, BILLING, FLYWAY);
    }

    @Test
    void rejectsANullFilter() {
        // act
        Throwable thrown = catchThrowable(() -> MigrationFilter.USE_ALL.and(null));

        // assert
        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessage("MigrationFilter must not be null!");
    }
}
