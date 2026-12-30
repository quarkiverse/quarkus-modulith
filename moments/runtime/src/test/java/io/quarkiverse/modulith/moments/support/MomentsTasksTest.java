package io.quarkiverse.modulith.moments.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.quarkiverse.modulith.moments.DayHasPassed;
import io.quarkiverse.modulith.moments.HourHasPassed;
import io.quarkiverse.modulith.moments.MinuteHasPassed;
import io.quarkiverse.modulith.moments.SecondHasPassed;

class MomentsTasksTest {

    final List<Object> events = new CopyOnWriteArrayList<>();

    Moments moments(String instant, Granularity granularity) {
        MomentsProperties properties = MomentsProperties.defaults().withGranularity(granularity)
                .withLocale(Locale.GERMANY);
        return new Moments(new MutableClock(Instant.parse(instant)), events::add, properties);
    }

    static Stream<Arguments> tasks() {
        return Stream.of(
                arguments(Granularity.SECONDS, List.of("* * * * * ?", "0 * * * * ?", "0 0 * * * ?", "0 0 0 * * ?"),
                        SecondHasPassed.of(LocalDateTime.of(2026, 11, 17, 23, 59, 59))),
                arguments(Granularity.MINUTES, List.of("0 * * * * ?", "0 0 * * * ?", "0 0 0 * * ?"),
                        MinuteHasPassed.of(LocalDateTime.of(2026, 11, 17, 23, 59))),
                arguments(Granularity.HOURS, List.of("0 0 * * * ?", "0 0 0 * * ?"),
                        HourHasPassed.of(LocalDateTime.of(2026, 11, 17, 23, 0))),
                arguments(Granularity.DAYS, List.of("0 0 0 * * ?"), DayHasPassed.of(LocalDate.of(2026, 11, 17))));
    }

    @ParameterizedTest
    @MethodSource("tasks")
    void scheduledTasksInvokeTheirCorrespondingMethod(Granularity granularity, List<String> expressions,
            Object published) {
        // arrange
        Moments moments = moments("2026-11-18T00:00:00.003Z", granularity);

        // act
        var tasks = moments.getTasksToBeScheduled();
        tasks.stream().filter(it -> it.hasGranularity(granularity)).forEach(it -> it.getTask().run());

        // assert
        assertThat(tasks).extracting(Moments.Task::getExpression).containsExactlyElementsOf(expressions);
        assertThat(tasks).extracting(Moments.Task::getGranularity)
                .containsExactlyElementsOf(Stream.of(Granularity.values()).filter(granularity::includes).toList());
        assertThat(events).containsExactly(published);
    }

    @Test
    void tasksToBeScheduledCannotBeChanged() {
        // arrange
        var tasks = moments("2026-11-18T00:00:00Z", Granularity.HOURS).getTasksToBeScheduled();

        // act
        Throwable thrown = catchThrowable(tasks::clear);

        // assert
        assertThat(thrown).isInstanceOf(UnsupportedOperationException.class);
    }
}
