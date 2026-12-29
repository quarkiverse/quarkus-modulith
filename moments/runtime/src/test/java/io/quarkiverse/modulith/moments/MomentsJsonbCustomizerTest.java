package io.quarkiverse.modulith.moments;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Month;
import java.time.Year;
import java.time.YearMonth;
import java.util.Locale;
import java.util.stream.Stream;

import jakarta.json.bind.Jsonb;
import jakarta.json.bind.JsonbBuilder;
import jakarta.json.bind.JsonbConfig;
import jakarta.json.bind.JsonbException;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class MomentsJsonbCustomizerTest {

    static final Jsonb JSONB = create();

    static Jsonb create() {
        JsonbConfig config = new JsonbConfig();
        new MomentsJsonbCustomizer().customize(config);
        return JsonbBuilder.create(config);
    }

    @AfterAll
    static void close() throws Exception {
        JSONB.close();
    }

    static Stream<Arguments> moments() {
        return Stream.of(
                arguments(SecondHasPassed.of(LocalDateTime.of(2026, 11, 16, 13, 0, 5)),
                        "{\"time\":\"2026-11-16T13:00:05\"}"),
                arguments(MinuteHasPassed.of(LocalDateTime.of(2026, 11, 16, 13, 5)), "{\"time\":\"2026-11-16T13:05:00\"}"),
                arguments(HourHasPassed.of(LocalDateTime.of(2026, 11, 16, 13, 0)), "{\"time\":\"2026-11-16T13:00:00\"}"),
                arguments(DayHasPassed.of(LocalDate.of(2026, 11, 16)), "{\"date\":\"2026-11-16\"}"),
                arguments(WeekHasPassed.of(Year.of(2026), 46, Locale.US),
                        "{\"year\":2026,\"week\":46,\"locale\":\"en-US\",\"startDate\":\"2026-11-08\","
                                + "\"endDate\":\"2026-11-14\"}"),
                arguments(WeekHasPassed.of(Year.of(2026), 46, Locale.GERMANY),
                        "{\"year\":2026,\"week\":46,\"locale\":\"de-DE\",\"startDate\":\"2026-11-09\","
                                + "\"endDate\":\"2026-11-15\"}"),
                arguments(MonthHasPassed.of(YearMonth.of(2026, 2)), "{\"month\":\"2026-02\"}"),
                arguments(QuarterHasPassed.of(Year.of(2026), Quarter.Q1),
                        "{\"year\":2026,\"quarter\":{\"quarter\":\"Q1\",\"startMonth\":1}}"),
                arguments(QuarterHasPassed.of(Year.of(2026), ShiftedQuarter.of(Quarter.Q3, Month.FEBRUARY)),
                        "{\"year\":2026,\"quarter\":{\"quarter\":\"Q3\",\"startMonth\":2}}"),
                arguments(YearHasPassed.of(2026), "{\"year\":2026}"),
                arguments(ShiftedQuarter.of(Quarter.Q4, Month.APRIL), "{\"quarter\":\"Q4\",\"startMonth\":4}"));
    }

    @ParameterizedTest
    @MethodSource("moments")
    void writesTheMomentAsTheJacksonModuleDoes(Object moment, String json) {
        // act
        String written = JSONB.toJson(moment);

        // assert
        assertThat(written).isEqualTo(json);
    }

    @ParameterizedTest
    @MethodSource("moments")
    void readsTheMomentBack(Object moment, String json) {
        // act
        Object read = JSONB.fromJson(json, moment.getClass());

        // assert
        assertThat(read).isEqualTo(moment);
    }

    @Test
    void readsAWeekWithoutItsDerivedDates() {
        // arrange
        String json = "{\"year\":2026,\"week\":46,\"locale\":\"en-US\"}";

        // act
        WeekHasPassed read = JSONB.fromJson(json, WeekHasPassed.class);

        // assert
        assertThat(read).isEqualTo(WeekHasPassed.of(Year.of(2026), 46, Locale.US));
    }

    @Test
    void reportsAStoredMomentItCannotRead() {
        // arrange
        String json = "{\"date\":20261116}";

        // act & assert
        assertThatThrownBy(() -> JSONB.fromJson(json, DayHasPassed.class))
                .isInstanceOf(JsonbException.class)
                .hasRootCauseInstanceOf(IllegalArgumentException.class)
                .hasRootCauseMessage("Property date must be a JsonString, got NUMBER");
    }
}
