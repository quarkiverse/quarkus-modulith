package io.quarkiverse.modulith.events.core;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import io.quarkiverse.modulith.events.EventPublication.Status;

class StoredStatusTest {

    private static final Optional<Instant> COMPLETED_AT = Optional.of(Instant.EPOCH);

    private final StoredStatus status = new StoredStatus();

    @ParameterizedTest
    @EnumSource(Status.class)
    void readsEveryStatusByItsName(Status known) {
        // act
        Status incomplete = status.read(known.name(), Optional.empty());
        Status dated = status.read(known.name(), COMPLETED_AT);

        // assert
        assertThat(incomplete).isEqualTo(known);
        assertThat(dated).isEqualTo(known);
        assertThat(status.reported).isEmpty();
    }

    @Test
    void readsAMissingStatusFromTheCompletionDate() {
        // act
        Status incomplete = status.read(null, Optional.empty());
        Status completed = status.read(null, COMPLETED_AT);

        // assert
        assertThat(incomplete).isEqualTo(Status.FAILED);
        assertThat(completed).isEqualTo(Status.COMPLETED);
        assertThat(status.reported).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({ "SUPERSEDED", "completed", "''", "' '" })
    void readsAnUnknownStatusFromTheCompletionDateAndReportsItOnce(String unknown) {
        // act
        Status incomplete = status.read(unknown, Optional.empty());
        Status completed = status.read(unknown, COMPLETED_AT);

        // assert
        assertThat(incomplete).isEqualTo(Status.FAILED);
        assertThat(completed).isEqualTo(Status.COMPLETED);
        assertThat(status.reported).containsExactly(unknown);
    }

    @Test
    void stopsReportingNewValuesAfterALimit() {
        // arrange
        for (int i = 0; i < StoredStatus.MAX_REPORTED; i++) {
            status.read("FUTURE_" + i, Optional.empty());
        }

        // act
        Status oneMore = status.read("FUTURE_ONE_MORE", Optional.empty());

        // assert
        assertThat(oneMore).isEqualTo(Status.FAILED);
        assertThat(status.reported).hasSize(StoredStatus.MAX_REPORTED).doesNotContain("FUTURE_ONE_MORE");
    }

    @ParameterizedTest
    @CsvSource({
            "SUPERSEDED, SUPERSEDED",
            "with-dash_and_9, with-dash_and_9",
            "'two\nlines', two?lines",
            "'x{} %s', x????s",
            "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789, ABCDEFGHIJKLMNOPQRSTUVWXYZ012345" })
    void printsAStoredValueWithoutControlCharactersAndShortened(String stored, String expected) {
        // act
        String printable = StoredStatus.printable(stored);

        // assert
        assertThat(printable).isEqualTo(expected);
    }
}
