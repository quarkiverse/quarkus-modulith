package io.quarkiverse.modulith.events.jpa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;
import java.util.concurrent.atomic.AtomicInteger;

import org.hibernate.JDBCException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class AbandonedStatusProbeTest {

    private final AbandonedStatusProbe probe = new AbandonedStatusProbe();
    private final AtomicInteger inserts = new AtomicInteger();

    @Test
    void asksATableThatAcceptsTheStatusOnce() {
        // act
        boolean first = probe.accepted(this::taken, "event_publication");
        boolean second = probe.accepted(this::taken, "event_publication");

        // assert
        assertThat(first).isTrue();
        assertThat(second).isTrue();
        assertThat(inserts).hasValue(1);
    }

    @ParameterizedTest
    @CsvSource({ "22030", "22001", "23514", "23513", "23000", "01000" })
    void remembersThatATableRejectsTheStatus(String sqlState) {
        // arrange
        Runnable rejected = () -> {
            inserts.incrementAndGet();
            throw new JDBCException("could not execute statement", new SQLException("value not permitted", sqlState));
        };

        // act
        boolean first = probe.accepted(rejected, "event_publication");
        boolean second = probe.accepted(rejected, "event_publication");

        // assert
        assertThat(first).isFalse();
        assertThat(second).isFalse();
        assertThat(inserts).hasValue(1);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = { "08006", "23502", "23505", "40001", "HY000" })
    void asksAgainAfterAFailureThatSaysNothingAboutTheStatus(String sqlState) {
        // arrange
        JDBCException failure = new JDBCException("could not execute statement",
                new SQLException("connection lost", sqlState));
        Runnable failing = () -> {
            inserts.incrementAndGet();
            throw failure;
        };

        // act & assert
        assertThatThrownBy(() -> probe.accepted(failing, "event_publication")).isSameAs(failure);
        assertThat(probe.accepted(this::taken, "event_publication")).isTrue();
        assertThat(inserts).hasValue(2);
    }

    @Test
    void refusesAnInsertThatWasNotRolledBack() {
        // act & assert
        assertThatThrownBy(() -> probe.accepted(inserts::incrementAndGet, "event_publication"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("The row that asks the table event_publication was not rolled back");
    }

    @Test
    void remembersThatATableStoredAnotherValueWithoutFailing() {
        // arrange
        Runnable truncated = () -> {
            inserts.incrementAndGet();
            throw new AbandonedStatusProbe.RolledBack(0);
        };

        // act
        boolean first = probe.accepted(truncated, "event_publication");
        boolean second = probe.accepted(truncated, "event_publication");
        boolean read = probe.comparable(inserts::incrementAndGet, "event_publication");

        // assert
        assertThat(first).isFalse();
        assertThat(second).isFalse();
        assertThat(read).isFalse();
        assertThat(inserts).hasValue(1);
    }

    @Test
    void comparesOnceAndNeverAsksToWriteForARead() {
        // arrange
        AtomicInteger queries = new AtomicInteger();

        // act
        boolean first = probe.comparable(queries::incrementAndGet, "event_publication");
        boolean second = probe.comparable(queries::incrementAndGet, "event_publication");

        // assert
        assertThat(first).isTrue();
        assertThat(second).isTrue();
        assertThat(queries).hasValue(1);
        assertThat(inserts).hasValue(0);
    }

    @Test
    void aTableThatComparesMayStillRejectTheWrite() {
        // arrange
        AtomicInteger queries = new AtomicInteger();
        Runnable rejected = () -> {
            throw new JDBCException("could not execute statement", new SQLException("check violated", "23514"));
        };

        // act
        boolean readBefore = probe.comparable(queries::incrementAndGet, "event_publication");
        boolean written = probe.accepted(rejected, "event_publication");
        boolean readAfter = probe.comparable(queries::incrementAndGet, "event_publication");

        // assert
        assertThat(readBefore).isTrue();
        assertThat(written).isFalse();
        assertThat(readAfter).isFalse();
        assertThat(queries).hasValue(1);
    }

    @Test
    void readsWithoutAskingOnceTheTableStoredTheStatus() {
        // arrange
        AtomicInteger queries = new AtomicInteger();

        // act
        boolean written = probe.accepted(this::taken, "event_publication");
        boolean read = probe.comparable(queries::incrementAndGet, "event_publication");

        // assert
        assertThat(written).isTrue();
        assertThat(read).isTrue();
        assertThat(queries).hasValue(0);
    }

    @Test
    void remembersThatATableCannotEvenCompareTheStatus() {
        // arrange
        AtomicInteger queries = new AtomicInteger();
        Runnable rejected = () -> {
            queries.incrementAndGet();
            throw new JDBCException("could not execute query", new SQLException("value not permitted", "22030"));
        };

        // act
        boolean first = probe.comparable(rejected, "event_publication");
        boolean second = probe.comparable(rejected, "event_publication");
        boolean written = probe.accepted(this::taken, "event_publication");

        // assert
        assertThat(first).isFalse();
        assertThat(second).isFalse();
        assertThat(written).isFalse();
        assertThat(queries).hasValue(1);
        assertThat(inserts).hasValue(0);
    }

    @Test
    void asksAgainAfterAQueryFailureThatSaysNothingAboutTheStatus() {
        // arrange
        AtomicInteger queries = new AtomicInteger();
        JDBCException failure = new JDBCException("could not execute query", new SQLException("connection lost", "08006"));
        Runnable failing = () -> {
            throw failure;
        };

        // act & assert
        assertThatThrownBy(() -> probe.comparable(failing, "event_publication")).isSameAs(failure);
        assertThat(probe.comparable(queries::incrementAndGet, "event_publication")).isTrue();
        assertThat(queries).hasValue(1);
    }

    private void taken() {
        inserts.incrementAndGet();
        throw new AbandonedStatusProbe.RolledBack(1);
    }
}
