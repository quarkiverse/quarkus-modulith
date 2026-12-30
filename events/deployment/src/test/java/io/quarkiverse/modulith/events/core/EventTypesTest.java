package io.quarkiverse.modulith.events.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.quarkiverse.modulith.events.tck.TckEvent;

class EventTypesTest {

    static final UUID PUBLICATION = new UUID(0, 42);

    private final ClassLoader contextLoader = Thread.currentThread().getContextClassLoader();

    @BeforeEach
    void forgetReportedTypes() {
        EventTypes.REPORTED_MISSING.clear();
    }

    @AfterEach
    void restoreContextLoader() {
        Thread.currentThread().setContextClassLoader(contextLoader);
        EventTypes.REPORTED_MISSING.clear();
    }

    @Test
    void printsAStoredNameWithoutWhatCouldForgeALogLine() {
        // arrange
        String forged = "com.acme.Gone\n2026-01-01 ERROR forged line";
        String longName = "a".repeat(300);

        // act
        Throwable thrown = catchThrowable(() -> EventTypes.load(PUBLICATION, forged));
        Throwable shortened = catchThrowable(() -> EventTypes.load(PUBLICATION, longName));

        // assert
        assertThat(thrown).isInstanceOf(IllegalStateException.class)
                .hasMessage("Cannot read event publication " + PUBLICATION
                        + " of type com.acme.Gone?2026-01-01?ERROR?forged?line");
        assertThat(thrown.getCause()).isInstanceOf(ClassNotFoundException.class)
                .hasMessage("com.acme.Gone?2026-01-01?ERROR?forged?line");
        assertThat(shortened).hasMessage("Cannot read event publication " + PUBLICATION + " of type " + "a".repeat(255));
        assertThat(EventTypes.REPORTED_MISSING).containsExactlyInAnyOrder("com.acme.Gone?2026-01-01?ERROR?forged?line",
                "a".repeat(255));
        assertThat(EventTypes.printable("[Lcom.acme.Outer$Inner_1;")).isEqualTo("[Lcom.acme.Outer$Inner_1;");
        assertThat(EventTypes.printable(null)).isEqualTo("?");
    }

    @Test
    void remembersOnlySoManyMissingTypes() {
        // act
        for (int i = 0; i <= EventTypes.MAX_REPORTED; i++) {
            String type = "com.acme.Missing" + i;
            catchThrowable(() -> EventTypes.load(PUBLICATION, type));
        }

        // assert
        assertThat(EventTypes.REPORTED_MISSING).hasSize(EventTypes.MAX_REPORTED)
                .doesNotContain("com.acme.Missing" + EventTypes.MAX_REPORTED);
    }

    @Test
    void loadsStoredEventTypes() {
        // arrange
        String type = TckEvent.class.getName();

        // act
        Class<?> loaded = EventTypes.load(PUBLICATION, type);

        // assert
        assertThat(loaded).isEqualTo(TckEvent.class);
    }

    @Test
    void loadsThroughItsOwnClassLoaderOnThreadsWithoutContextLoader() {
        // arrange
        Thread.currentThread().setContextClassLoader(null);

        // act
        Class<?> loaded = EventTypes.load(PUBLICATION, TckEvent.class.getName());

        // assert
        assertThat(loaded).isEqualTo(TckEvent.class);
    }

    @Test
    void namesThePublicationWhenTheTypeIsGone() {
        // arrange
        String type = "com.acme.Removed";

        // act & assert
        assertThatThrownBy(() -> EventTypes.load(PUBLICATION, type)).isInstanceOf(IllegalStateException.class)
                .hasMessage("Cannot read event publication " + PUBLICATION + " of type com.acme.Removed")
                .hasCauseInstanceOf(ClassNotFoundException.class);
    }

    @Test
    void reportsAMissingTypeOnceAndFailsEveryRead() {
        // arrange
        String type = "com.acme.RemovedTwice";
        UUID other = new UUID(0, 43);

        // act
        Throwable first = catchThrowable(() -> EventTypes.load(PUBLICATION, type));
        Throwable second = catchThrowable(() -> EventTypes.load(other, type));

        // assert
        assertThat(first).hasMessage("Cannot read event publication " + PUBLICATION + " of type " + type);
        assertThat(second).hasMessage("Cannot read event publication " + other + " of type " + type);
        assertThat(EventTypes.REPORTED_MISSING).contains(type);
    }
}
