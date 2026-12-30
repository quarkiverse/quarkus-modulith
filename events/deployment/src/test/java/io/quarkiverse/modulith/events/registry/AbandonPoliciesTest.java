package io.quarkiverse.modulith.events.registry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import io.quarkiverse.modulith.events.AbandonPolicy;
import io.quarkiverse.modulith.events.AbandonPolicy.Decision;
import io.quarkiverse.modulith.events.EventPublication.Status;
import io.quarkiverse.modulith.events.core.PublicationTargetIdentifier;
import io.quarkiverse.modulith.events.core.TargetEventPublication;
import io.quarkiverse.modulith.events.tck.TckEvent;

class AbandonPoliciesTest {

    @ParameterizedTest
    @CsvSource({ "1, false", "2, false", "3, true", "4, true" })
    void abandonsAtTheAttemptLimitWithoutPolicies(int attempts, boolean expected) {
        // arrange
        AbandonPolicies policies = new AbandonPolicies(List.of(), OptionalInt.of(3));

        // act
        boolean abandon = policies.shouldAbandon(publication("e-1", attempts));

        // assert
        assertThat(abandon).isEqualTo(expected);
        assertThat(policies.isActive()).isTrue();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(ints = -1)
    void neverAbandonsWithoutPoliciesAndWithoutLimit(Integer configured) {
        // arrange
        OptionalInt limit = Optional.ofNullable(configured).map(OptionalInt::of).orElseGet(OptionalInt::empty);
        AbandonPolicies policies = new AbandonPolicies(List.of(), limit);

        // act
        boolean abandon = policies.shouldAbandon(publication("e-1", Integer.MAX_VALUE));

        // assert
        assertThat(abandon).isFalse();
        assertThat(policies.isActive()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(ints = { 0, -2, Integer.MIN_VALUE })
    void rejectsALimitThatWouldAbandonEveryPublication(int configured) {
        // act & assert
        assertThatThrownBy(() -> new AbandonPolicies(List.of(), OptionalInt.of(configured)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("quarkus.modulith.events.resubmission.abandon-after-attempts must be at least 1, or -1 to"
                        + " never abandon, got " + configured);
    }

    @ParameterizedTest
    @CsvSource({
            "abandon-first, 0, true",
            "retain-first, 9, false",
            "second-abandons, 0, true",
            "second-retains, 9, false",
            "nobody-decides, 2, false",
            "nobody-decides, 3, true" })
    void theFirstPolicyThatDecidesWinsAndTheLimitDecidesOtherwise(String event, int attempts, boolean expected) {
        // arrange
        List<String> asked = new ArrayList<>();
        AbandonPolicy first = publication -> {
            asked.add("first");
            return switch (((TckEvent) publication.getEvent()).id()) {
                case "abandon-first" -> Decision.ABANDON;
                case "retain-first" -> Decision.RETAIN;
                default -> Decision.DEFAULT;
            };
        };
        AbandonPolicy second = publication -> {
            asked.add("second");
            return switch (((TckEvent) publication.getEvent()).id()) {
                case "abandon-first", "second-retains" -> Decision.RETAIN;
                case "retain-first", "second-abandons" -> Decision.ABANDON;
                default -> Decision.DEFAULT;
            };
        };
        AbandonPolicies policies = new AbandonPolicies(List.of(first, second), OptionalInt.of(3));

        // act
        boolean abandon = policies.shouldAbandon(publication(event, attempts));

        // assert
        assertThat(abandon).isEqualTo(expected);
        assertThat(asked).isEqualTo(event.endsWith("-first") ? List.of("first") : List.of("first", "second"));
    }

    @Test
    void aPolicyAloneDecidesWithoutLimit() {
        // arrange
        AbandonPolicies policies = new AbandonPolicies(
                List.of(publication -> publication.getCompletionAttempts() > 1 ? Decision.ABANDON : Decision.DEFAULT),
                OptionalInt.empty());

        // act
        boolean second = policies.shouldAbandon(publication("e-1", 2));
        boolean first = policies.shouldAbandon(publication("e-1", 1));

        // assert
        assertThat(policies.isActive()).isTrue();
        assertThat(second).isTrue();
        assertThat(first).isFalse();
    }

    @ParameterizedTest
    @CsvSource({ "PUBLISHED, 0, false", "PUBLISHED, 1, true", "FAILED, 0, true", "PROCESSING, 1, true" })
    void neverGivesUpOnAPublicationThatWasNotDeliveredYet(Status status, int attempts, boolean expected) {
        // arrange
        List<String> asked = new ArrayList<>();
        AbandonPolicies policies = new AbandonPolicies(List.of(publication -> {
            asked.add("policy");
            return Decision.ABANDON;
        }), OptionalInt.empty());
        TargetEventPublication publication = TargetEventPublication.of(UUID.randomUUID(), new TckEvent("e-1"),
                TckEvent.class.getName(), PublicationTargetIdentifier.of("billing.on-order"), Instant.EPOCH,
                Optional.empty(), status, attempts, Optional.empty());

        // act
        boolean abandon = policies.shouldAbandon(publication);

        // assert
        assertThat(abandon).isEqualTo(expected);
        assertThat(asked).hasSize(expected ? 1 : 0);
    }

    @Test
    void aPolicyWithoutDecisionLeavesItToTheNext() {
        // arrange
        AbandonPolicies policies = new AbandonPolicies(List.of(publication -> null, publication -> Decision.ABANDON),
                OptionalInt.empty());

        // act
        boolean abandon = policies.shouldAbandon(publication("e-1", 0));

        // assert
        assertThat(abandon).isTrue();
    }

    @Test
    void aFailingPolicyRetainsThePublicationEveryTime() {
        // arrange
        AbandonPolicy failing = publication -> {
            throw new IllegalStateException("no connection to the order service");
        };
        AbandonPolicies policies = new AbandonPolicies(List.of(failing, publication -> Decision.ABANDON),
                OptionalInt.of(1));

        // act
        boolean first = policies.shouldAbandon(publication("e-1", 5));
        boolean again = policies.shouldAbandon(publication("e-2", 5));

        // assert
        assertThat(first).isFalse();
        assertThat(again).isFalse();
        assertThat(policies.failing).containsExactly(failing.getClass().getName());
    }

    @Test
    void replacesThePoliciesAndKeepsTheLimit() {
        // arrange
        AbandonPolicies beans = new AbandonPolicies(List.of(publication -> Decision.RETAIN), OptionalInt.of(3));

        // act
        AbandonPolicies given = beans.withPolicy(
                publication -> publication.getCompletionAttempts() == 1 ? Decision.ABANDON : Decision.DEFAULT);

        // assert
        assertThat(given.shouldAbandon(publication("e-1", 1))).isTrue();
        assertThat(given.shouldAbandon(publication("e-1", 2))).isFalse();
        assertThat(given.shouldAbandon(publication("e-1", 3))).isTrue();
        assertThat(beans.shouldAbandon(publication("e-1", 3))).isFalse();
    }

    @Test
    void takesTheBeansInTheirOrderAndTheConfiguredLimit() {
        // arrange
        AbandonPolicies policies = new AbandonPolicies();
        policies.policyBeans = List.of(publication -> Decision.DEFAULT, publication -> Decision.RETAIN,
                publication -> Decision.ABANDON);
        policies.config = FakeEventsConfig.defaults().withAbandonAfter(1);

        // act
        boolean before = policies.isActive();
        policies.init();

        // assert
        assertThat(before).isFalse();
        assertThat(policies.isActive()).isTrue();
        assertThat(policies.shouldAbandon(publication("e-1", 9))).isFalse();
        assertThat(policies.limit).hasValue(1);
    }

    static TargetEventPublication publication(String event, int attempts) {
        return TargetEventPublication.of(UUID.randomUUID(), new TckEvent(event), TckEvent.class.getName(),
                PublicationTargetIdentifier.of("billing.on-order"), Instant.EPOCH, Optional.empty(), Status.FAILED,
                attempts, Optional.empty());
    }
}
