package io.quarkiverse.modulith.events.jpa;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import io.quarkiverse.modulith.events.EventPublication.Status;

class UnknownStoredStatusTest {

    @ParameterizedTest
    @ValueSource(ints = { 0, 1, 3 })
    void explainsAReadThatMetAnUnknownStatusHoweverDeepTheCauseIs(int wrappers) {
        // arrange
        RuntimeException failure = wrapped(enumFailure(), wrappers);

        // act
        RuntimeException explained = UnknownStoredStatus.explain(failure);

        // assert
        assertThat(explained).isInstanceOf(IllegalStateException.class).hasMessage(UnknownStoredStatus.MESSAGE)
                .hasCause(failure);
    }

    @Test
    void leavesOtherFailuresAsTheyAre() {
        // arrange
        RuntimeException otherEnum = new IllegalArgumentException("No enum constant java.time.DayOfWeek.SOMEDAY");
        RuntimeException withoutMessage = new IllegalStateException(new IllegalArgumentException());
        RuntimeException otherType = new IllegalStateException("No enum constant "
                + Status.class.getCanonicalName() + ".SUPERSEDED");
        RuntimeException tooDeep = wrapped(enumFailure(), 8);

        // act & assert
        assertThat(UnknownStoredStatus.explain(otherEnum)).isSameAs(otherEnum);
        assertThat(UnknownStoredStatus.explain(withoutMessage)).isSameAs(withoutMessage);
        assertThat(UnknownStoredStatus.explain(otherType)).isSameAs(otherType);
        assertThat(UnknownStoredStatus.explain(tooDeep)).isSameAs(tooDeep);
    }

    private static RuntimeException enumFailure() {
        try {
            Status.valueOf("SUPERSEDED");
            throw new AssertionError("SUPERSEDED is a status now, pick another name");
        } catch (IllegalArgumentException e) {
            return e;
        }
    }

    private static RuntimeException wrapped(RuntimeException failure, int wrappers) {
        RuntimeException wrapped = failure;
        for (int i = 0; i < wrappers; i++) {
            wrapped = new IllegalStateException("wrapper " + i, wrapped);
        }
        return wrapped;
    }
}
