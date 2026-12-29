package io.quarkiverse.modulith.test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mock;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import jakarta.enterprise.event.Event;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ScenarioUnitTest {

    private static final Duration WAIT = Duration.ofMillis(150);

    private final DefaultAssertablePublishedEvents events = new DefaultAssertablePublishedEvents();
    private final List<String> cleaned = new ArrayList<>();

    static Stream<Arguments> states() {
        return Stream.of(
                Arguments.of(null, false),
                Arguments.of(false, false),
                Arguments.of(true, true),
                Arguments.of(List.of(), false),
                Arguments.of(List.of(1), true),
                Arguments.of(Optional.empty(), false),
                Arguments.of(Optional.of(1), true),
                Arguments.of("value", true));
    }

    @ParameterizedTest
    @MethodSource("states")
    void acceptsChangedStatesByDefault(Object state, boolean changed) {
        // act
        boolean result = Scenario.isChanged(state);

        // assert
        assertThat(result).isEqualTo(changed);
        assertThat(Scenario.defaultAcceptance().test(state)).isEqualTo(changed);
    }

    @Test
    void succeedsIfTheUnexpectedEventDoesNotArrive() {
        // arrange
        EventResult<String, String> result = stimulus().forEventOfType(String.class);

        // act
        Throwable failure = catchThrowable(result::notToArrive);

        // assert
        assertThat(failure).isNull();
        assertThat(cleaned).containsExactly("result");
    }

    @Test
    void failsIfTheUnexpectedEventArrives() {
        // arrange
        EventResult<String, String> result = stimulus("foo").forEventOfType(String.class);

        // act
        Throwable failure = catchThrowable(result::notToArrive);

        // assert
        assertThat(failure).isInstanceOf(AssertionError.class).hasMessage("Expected no event of type java.lang.String "
                + "(potentially further constrained using matching clauses above) to be published but found one in "
                + "[ foo ]!");
        assertThat(cleaned).containsExactly("result");
    }

    @Test
    void succeedsIfAnEventNotMatchingTheFilterArrives() {
        // arrange
        EventResult<String, String> result = stimulus("foo", 1).forEventOfType(String.class).matching(String::isEmpty);

        // act
        Throwable failure = catchThrowable(result::notToArrive);

        // assert
        assertThat(failure).isNull();
    }

    @Test
    void passesTheStimulusResultToTheVerificationIfTheEventDoesNotArrive() {
        // arrange
        List<String> verified = new ArrayList<>();
        EventResult<String, String> result = stimulus().forEventOfType(String.class);

        // act
        result.notToArriveAndVerify(verified::add);

        // assert
        assertThat(verified).containsExactly("result");
        assertThat(cleaned).containsExactly("result");
    }

    @Test
    void doesNotVerifyIfTheUnexpectedEventArrives() {
        // arrange
        List<String> verified = new ArrayList<>();
        EventResult<String, String> result = stimulus("foo").forEventOfType(String.class);

        // act
        Throwable failure = catchThrowable(() -> result.notToArriveAndVerify(verified::add));

        // assert
        assertThat(failure).isInstanceOf(AssertionError.class).hasMessageStartingWith("Expected no event of type");
        assertThat(verified).isEmpty();
    }

    @Test
    void cleansUpWhenTheVerificationOfTheAbsentEventFails() {
        // arrange
        EventResult<String, String> result = stimulus().forEventOfType(String.class);

        // act
        Throwable failure = catchThrowable(() -> result.notToArriveAndVerify(it -> {
            throw new IllegalStateException("verification of " + it);
        }));

        // assert
        assertThat(failure).isInstanceOf(IllegalStateException.class).hasMessage("verification of result");
        assertThat(cleaned).containsExactly("result");
    }

    @Test
    void rejectsAMissingVerificationOfTheAbsentEvent() {
        // arrange
        EventResult<String, String> result = stimulus().forEventOfType(String.class);

        // act
        Throwable failure = catchThrowable(() -> result.notToArriveAndVerify(null));

        // assert
        assertThat(failure).isInstanceOf(NullPointerException.class).hasMessage("Consumer must not be null!");
        assertThat(cleaned).isEmpty();
    }

    @Test
    void expectsNoEventAfterAStateChangeWithoutWaitingAgain() {
        // arrange
        List<String> verified = new ArrayList<>();
        EventResult<String, String> result = stimulus(1).andWaitForStateChange(() -> "state").andExpect(String.class);

        // act
        result.notToArriveAndVerify(verified::add);
        result.notToArrive();

        // assert
        assertThat(verified).containsExactly("result");
        assertThat(cleaned).containsExactly("result");
    }

    @Test
    void failsAfterAStateChangeIfTheUnexpectedEventWasPublished() {
        // arrange
        EventResult<Integer, String> result = stimulus("foo", 1).andWaitForStateChange(() -> "state")
                .andExpect(Integer.class).matching(it -> it > 0);

        // act
        Throwable failure = catchThrowable(result::notToArrive);

        // assert
        assertThat(failure).isInstanceOf(AssertionError.class).hasMessage("Expected no event of type java.lang.Integer "
                + "(potentially further constrained using matching clauses above) to be published but found one in "
                + "[ foo, 1 ]!");
    }

    /**
     * @return a stimulus that publishes the given events and returns {@code result}
     */
    @SuppressWarnings("unchecked")
    private When<String> stimulus(Object... published) {
        Scenario scenario = new Scenario(new DirectTransactionOperations(), mock(Event.class), events);
        return scenario.stimulate(() -> {
            Stream.of(published).forEach(events::add);
            return "result";
        }).andCleanup(cleaned::add).andWaitAtMost(WAIT);
    }
}
