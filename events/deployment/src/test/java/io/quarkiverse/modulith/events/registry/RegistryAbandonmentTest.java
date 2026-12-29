package io.quarkiverse.modulith.events.registry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import io.quarkiverse.modulith.events.AbandonPolicy;
import io.quarkiverse.modulith.events.AbandonPolicy.Decision;
import io.quarkiverse.modulith.events.EventPublication;
import io.quarkiverse.modulith.events.EventPublication.Status;
import io.quarkiverse.modulith.events.ResubmissionOptions;
import io.quarkiverse.modulith.events.core.EventPublicationRepository;
import io.quarkiverse.modulith.events.core.PublicationTargetIdentifier;
import io.quarkiverse.modulith.events.core.TargetEventPublication;
import io.quarkiverse.modulith.events.tck.InMemoryEventPublicationRepository;
import io.quarkiverse.modulith.events.tck.Publications;
import io.quarkiverse.modulith.events.tck.TckEvent;

/**
 * How the registry gives up on publications: when a delivery fails, retroactively, and in every resubmission.
 */
class RegistryAbandonmentTest {

    static final Instant NOW = Instant.parse("2026-03-01T12:00:00Z");
    static final String LISTENER = "billing.on-order";
    static final IllegalStateException FAILURE = new IllegalStateException("listener failed");
    static final AbandonPolicy BY_EVENT = publication -> switch (((TckEvent) publication.getEvent()).id()) {
        case "vip" -> Decision.RETAIN;
        case "spam" -> Decision.ABANDON;
        default -> Decision.DEFAULT;
    };

    final InMemoryEventPublicationRepository repository = new InMemoryEventPublicationRepository();
    final RecordingRedelivery redelivery = new RecordingRedelivery(Set.of(LISTENER));
    final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    @Test
    void abandonsAPublicationWhoseDeliveryFailsAtTheAttemptLimit() {
        // arrange
        DefaultEventPublicationRegistry registry = registry(repository, FakeEventsConfig.defaults().withAbandonAfter(2));
        List<UUID> ids = registry.store(new TckEvent("e-1"), List.of(LISTENER, "mail.on-order"));

        // act
        registry.markProcessing(ids.get(0));
        registry.markFailed(ids.get(0), FAILURE);
        Status afterTheFirstFailure = Publications.single(repository.findByStatus(Status.FAILED)).getStatus();
        registry.markProcessing(ids.get(0));
        registry.markFailed(ids.get(0), FAILURE);
        registry.markProcessing(ids.get(1));
        registry.markFailed(ids.get(1), FAILURE);

        // assert
        assertThat(afterTheFirstFailure).isEqualTo(Status.FAILED);
        assertThat(Publications.single(repository.findAbandonedPublications())).satisfies(p -> {
            assertThat(p.getIdentifier()).isEqualTo(ids.get(0));
            assertThat(p.getStatus()).isEqualTo(Status.ABANDONED);
            assertThat(p.getCompletionDate()).hasValue(NOW);
            assertThat(p.getCompletionAttempts()).isEqualTo(2);
        });
        assertThat(registry.findIncompletePublications()).extracting(EventPublication::getIdentifier,
                EventPublication::getStatus).containsExactly(tuple(ids.get(1), Status.FAILED));
        assertThat(registry.findAll()).as("an abandoned publication is not completed").isEmpty();
        assertThat(registry.findAbandoned()).extracting(EventPublication::getIdentifier).containsExactly(ids.get(0));
    }

    @ParameterizedTest
    @CsvSource({ ", 0", "-1, 0", "5, 1" })
    void readsAFailedPublicationOnlyWhenSomethingCanAbandonIt(Integer limit, int expectedReads) {
        // arrange
        ReadCountingRepository counting = new ReadCountingRepository();
        FakeEventsConfig config = Optional.ofNullable(limit).map(FakeEventsConfig.defaults()::withAbandonAfter)
                .orElseGet(FakeEventsConfig::defaults);
        DefaultEventPublicationRegistry registry = registry(counting, config);
        UUID id = registry.store(new TckEvent("e-1"), List.of(LISTENER)).get(0);
        registry.markProcessing(id);

        // act
        registry.markFailed(id, FAILURE);

        // assert
        assertThat(counting.reads).hasValue(expectedReads);
        assertThat(Publications.single(counting.findIncompletePublications()).getStatus()).isEqualTo(Status.FAILED);
    }

    @ParameterizedTest
    @CsvSource({
            "vip, 2, FAILED",
            "spam, 1, ABANDONED",
            "plain, 1, FAILED",
            "plain, 2, ABANDONED" })
    void asksThePoliciesBeforeTheLimitWhenADeliveryFails(String event, int attempts, Status expected) {
        // arrange
        DefaultEventPublicationRegistry registry = registry(repository, FakeEventsConfig.defaults().withAbandonAfter(2),
                BY_EVENT);
        UUID id = registry.store(new TckEvent(event), List.of(LISTENER)).get(0);
        for (int attempt = 0; attempt < attempts; attempt++) {
            registry.markProcessing(id);
        }

        // act
        registry.markFailed(id, FAILURE);

        // assert
        assertThat(Publications.single(repository.findByStatus(expected)).getIdentifier()).isEqualTo(id);
    }

    @Test
    void aPolicyAbandonsWithoutAttemptLimit() {
        // arrange
        DefaultEventPublicationRegistry registry = registry(repository, FakeEventsConfig.defaults(), BY_EVENT);
        UUID spam = registry.store(new TckEvent("spam"), List.of(LISTENER)).get(0);
        UUID plain = registry.store(new TckEvent("plain"), List.of(LISTENER)).get(0);
        registry.markProcessing(spam);
        registry.markProcessing(plain);

        // act
        registry.markFailed(spam, FAILURE);
        registry.markFailed(plain, FAILURE);

        // assert
        assertThat(Publications.events(repository.findAbandonedPublications())).containsExactly("spam");
        assertThat(Publications.events(repository.findByStatus(Status.FAILED))).containsExactly("plain");
    }

    @Test
    void leavesThePublicationFailedAndTreatsItAsAbandonedWhenTheStoreCannotRecordIt() {
        // arrange
        StatusOnlyRepository statusOnly = new StatusOnlyRepository();
        DefaultEventPublicationRegistry registry = registry(statusOnly, FakeEventsConfig.defaults().withAbandonAfter(1));
        UUID id = registry.store(new TckEvent("e-1"), List.of(LISTENER)).get(0);
        registry.markProcessing(id);

        // act
        registry.markFailed(id, FAILURE);
        int resubmitted = registry.resubmitIncompletePublications(p -> true);
        int resubmittedFailed = registry.resubmit(ResubmissionOptions.defaults());
        int applied = registry.applyAbandonPolicy();

        // assert
        assertThat(Publications.single(statusOnly.findIncompletePublications()).getStatus()).isEqualTo(Status.FAILED);
        assertThat(resubmitted).isZero();
        assertThat(resubmittedFailed).isZero();
        assertThat(applied).isZero();
        assertThat(redelivery.redelivered).isEmpty();
        assertThat(registry.findAbandoned()).extracting(EventPublication::getIdentifier).containsExactly(id);
    }

    @Test
    void marksThePublicationFailedWhenAbandoningItFails() {
        // arrange
        BrokenAbandonRepository broken = new BrokenAbandonRepository();
        DefaultEventPublicationRegistry registry = registry(broken, FakeEventsConfig.defaults().withAbandonAfter(1));
        UUID id = registry.store(new TckEvent("e-1"), List.of(LISTENER)).get(0);
        registry.markProcessing(id);

        // act
        registry.markFailed(id, FAILURE);

        // assert
        assertThat(Publications.single(broken.findIncompletePublications())).satisfies(p -> {
            assertThat(p.getStatus()).isEqualTo(Status.FAILED);
            assertThat(p.getCompletionAttempts()).isEqualTo(1);
        });
    }

    @Test
    void aFailureOfAPublicationThatIsNoLongerProcessingDoesNotAbandonIt() {
        // arrange
        DefaultEventPublicationRegistry registry = registry(repository, FakeEventsConfig.defaults().withAbandonAfter(1));
        TargetEventPublication completed = create("completed-meanwhile", Status.PROCESSING, 1, 60);
        TargetEventPublication claimed = create("claimed-meanwhile", Status.RESUBMITTED, 1, 60);
        repository.markCompleted(completed.getIdentifier(), NOW.minusSeconds(1));

        // act
        registry.markFailed(completed.getIdentifier(), FAILURE);
        registry.markFailed(claimed.getIdentifier(), FAILURE);
        registry.markFailed(UUID.randomUUID(), FAILURE);

        // assert
        assertThat(repository.findAbandonedPublications()).isEmpty();
        assertThat(Publications.events(repository.findCompletedPublications())).containsExactly("completed-meanwhile");
        assertThat(Publications.events(repository.findByStatus(Status.FAILED))).containsExactly("claimed-meanwhile");
    }

    @Test
    void abandonsSettledPublicationsRetroactivelyPageByPage() {
        // arrange
        DefaultEventPublicationRegistry registry = registry(repository, FakeEventsConfig.defaults().withAbandonAfter(2));
        create("failed-by-2.1.0-a", Status.FAILED, 2, 5000);
        create("failed-by-2.1.0-b", Status.FAILED, 3, 4900);
        create("failed-recently", Status.FAILED, 2, 10);
        create("failed-below-the-limit", Status.FAILED, 1, 4800);
        create("delivery-of-a-dead-instance", Status.PROCESSING, 2, 4700);
        create("claim-of-a-dead-instance", Status.RESUBMITTED, 2, 4600);
        create("never-delivered", Status.PUBLISHED, 2, 4500);
        create("being-delivered", Status.PROCESSING, 2, 60);
        create("just-claimed", Status.RESUBMITTED, 2, 50);
        create("just-published", Status.PUBLISHED, 2, 40);

        // act
        int abandoned = registry.applyAbandonPolicy();
        int again = registry.applyAbandonPolicy();

        // assert
        assertThat(abandoned).isEqualTo(6);
        assertThat(again).isZero();
        assertThat(repository.findAbandonedPublications()).extracting(p -> ((TckEvent) p.getEvent()).id(),
                p -> p.getCompletionDate().orElseThrow(), TargetEventPublication::getStatus).containsExactly(
                        tuple("failed-by-2.1.0-a", NOW, Status.ABANDONED),
                        tuple("failed-by-2.1.0-b", NOW, Status.ABANDONED),
                        tuple("delivery-of-a-dead-instance", NOW, Status.ABANDONED),
                        tuple("claim-of-a-dead-instance", NOW, Status.ABANDONED),
                        tuple("never-delivered", NOW, Status.ABANDONED),
                        tuple("failed-recently", NOW, Status.ABANDONED));
        assertThat(repository.findIncompletePublications()).extracting(p -> ((TckEvent) p.getEvent()).id(),
                TargetEventPublication::getStatus).containsExactly(
                        tuple("failed-below-the-limit", Status.FAILED),
                        tuple("being-delivered", Status.PROCESSING),
                        tuple("just-claimed", Status.RESUBMITTED),
                        tuple("just-published", Status.PUBLISHED));
    }

    @Test
    void appliesAGivenPolicyInPlaceOfThePolicyBeans() {
        // arrange
        DefaultEventPublicationRegistry registry = registry(repository, FakeEventsConfig.defaults().withAbandonAfter(2),
                publication -> Decision.RETAIN);
        create("spam", Status.FAILED, 0, 30);
        create("vip", Status.FAILED, 9, 20);
        create("tired", Status.FAILED, 2, 10);
        create("plain", Status.FAILED, 1, 5);

        // act
        int withBeans = registry.applyAbandonPolicy();
        int withGivenPolicy = registry.applyAbandonPolicy(BY_EVENT);

        // assert
        assertThat(withBeans).isZero();
        assertThat(withGivenPolicy).isEqualTo(2);
        assertThat(Publications.events(repository.findAbandonedPublications())).containsExactly("spam", "tired");
        assertThat(Publications.events(repository.findByStatus(Status.FAILED))).containsExactly("vip", "plain");
    }

    @Test
    void appliesNothingWithoutPolicyAndLimitUnlessGivenAPolicy() {
        // arrange
        ReadCountingRepository counting = new ReadCountingRepository();
        DefaultEventPublicationRegistry registry = registry(counting, FakeEventsConfig.defaults());
        counting.create(publication("tired", Status.FAILED, 99, 10));

        // act
        int withoutPolicy = registry.applyAbandonPolicy();
        int failedAfterwards = counting.countByStatus(Status.FAILED);
        int withPolicy = registry.applyAbandonPolicy(
                publication -> publication.getCompletionAttempts() > 50 ? Decision.ABANDON : Decision.DEFAULT);

        // assert
        assertThat(withoutPolicy).isZero();
        assertThat(failedAfterwards).isEqualTo(1);
        assertThat(withPolicy).isEqualTo(1);
        assertThat(Publications.events(counting.findAbandonedPublications())).containsExactly("tired");
    }

    @Test
    void leavesAPublicationAnotherInstanceChangedSinceItWasRead() {
        // arrange
        RacingRepository racing = new RacingRepository(store -> store.findByStatus(Status.FAILED).stream()
                .filter(p -> !((TckEvent) p.getEvent()).id().equals("untouched"))
                .forEach(p -> {
                    if (((TckEvent) p.getEvent()).id().equals("claimed")) {
                        store.claim(p.getIdentifier(), Set.of(Status.FAILED), NOW, NOW);
                    } else {
                        store.markCompleted(p.getIdentifier(), NOW);
                    }
                }));
        DefaultEventPublicationRegistry registry = registry(racing, FakeEventsConfig.defaults().withAbandonAfter(1)
                .withBatchSize(10));
        racing.create(publication("claimed", Status.FAILED, 1, 30));
        racing.create(publication("completed", Status.FAILED, 1, 20));
        racing.create(publication("untouched", Status.FAILED, 1, 10));

        // act
        int abandoned = registry.applyAbandonPolicy();

        // assert
        assertThat(abandoned).isEqualTo(1);
        assertThat(Publications.events(racing.findAbandonedPublications())).containsExactly("untouched");
        assertThat(Publications.events(racing.findByStatus(Status.RESUBMITTED))).containsExactly("claimed");
        assertThat(Publications.events(racing.findCompletedPublications())).containsExactly("completed");
    }

    @Test
    void leavesAStaleDeliveryAnotherInstanceTakesOverConcurrently() {
        // arrange
        ConflictingRepository conflicting = new ConflictingRepository("40001");
        DefaultEventPublicationRegistry registry = registry(conflicting,
                FakeEventsConfig.defaults().withAbandonAfter(1));
        conflicting.create(publication("stuck", Status.PROCESSING, 1, 3600));

        // act
        int abandoned = registry.applyAbandonPolicy();

        // assert
        assertThat(abandoned).isZero();
        assertThat(Publications.events(conflicting.findByStatus(Status.PROCESSING))).containsExactly("stuck");
    }

    @Test
    void leavesAStaleDeliveryFailedWhenTheStoreCannotRecordThatItIsAbandoned() {
        // arrange
        StatusOnlyRepository statusOnly = new StatusOnlyRepository();
        DefaultEventPublicationRegistry registry = registry(statusOnly, FakeEventsConfig.defaults().withAbandonAfter(1));
        statusOnly.create(publication("stuck", Status.PROCESSING, 1, 3600));

        // act
        int abandoned = registry.applyAbandonPolicy();

        // assert
        assertThat(abandoned).isZero();
        assertThat(Publications.events(statusOnly.findByStatus(Status.FAILED))).containsExactly("stuck");
        assertThat(registry.findAbandoned()).extracting(p -> ((TckEvent) p.getEvent()).id()).containsExactly("stuck");
    }

    @Test
    void listsAndDeletesRecordedAbandonedPublicationsAndFailedOnesThatCountAsAbandoned() {
        // arrange
        DefaultEventPublicationRegistry registry = registry(repository, FakeEventsConfig.defaults().withAbandonAfter(2));
        DefaultAbandonedEventPublications abandoned = new DefaultAbandonedEventPublications();
        abandoned.registry = registry;
        TargetEventPublication recordedLongAgo = create("recorded-long-ago", Status.FAILED, 2, 900);
        create("failed-by-2.1.0", Status.FAILED, 2, 1000);
        TargetEventPublication recorded = create("recorded", Status.FAILED, 2, 800);
        create("failed-below-the-limit", Status.FAILED, 1, 700);
        create("being-delivered", Status.PROCESSING, 2, 60);
        TargetEventPublication completed = create("completed", Status.PROCESSING, 2, 600);
        repository.markAbandoned(recordedLongAgo.getIdentifier(), NOW.minusSeconds(7200), Optional.empty());
        repository.markAbandoned(recorded.getIdentifier(), NOW.minusSeconds(60), Optional.empty());
        repository.markCompleted(completed.getIdentifier(), NOW.minusSeconds(7200));

        // act
        List<EventPublication> found = abandoned.findAll();
        int deletedByAge = abandoned.deletePublicationsOlderThan(Duration.ofHours(1));
        int deletedByFilter = abandoned.deletePublications(p -> !((TckEvent) p.getEvent()).id().equals("recorded"));
        List<EventPublication> left = abandoned.findAll();

        // assert
        assertThat(found).extracting(p -> ((TckEvent) p.getEvent()).id(), EventPublication::getStatus).containsExactly(
                tuple("failed-by-2.1.0", Status.FAILED), tuple("recorded-long-ago", Status.ABANDONED),
                tuple("recorded", Status.ABANDONED));
        assertThat(deletedByAge).as("only a recorded abandoned publication has a date it was abandoned at").isEqualTo(1);
        assertThat(deletedByFilter).isEqualTo(1);
        assertThat(left).extracting(p -> ((TckEvent) p.getEvent()).id()).containsExactly("recorded");
        assertThat(Publications.events(repository.findIncompletePublications()))
                .containsExactly("failed-below-the-limit", "being-delivered");
        assertThat(Publications.events(repository.findCompletedPublications())).containsExactly("completed");
    }

    @Test
    void noPolicyKeepsAPublicationFromItsFirstDelivery() {
        // arrange
        DefaultEventPublicationRegistry registry = registry(repository, FakeEventsConfig.defaults().withAbandonAfter(1),
                publication -> Decision.ABANDON);
        create("new", Status.PUBLISHED, 0, 40);

        // act
        int abandoned = registry.applyAbandonPolicy();
        int submitted = registry.resubmitIncompletePublications(p -> true);

        // assert
        assertThat(abandoned).isZero();
        assertThat(submitted).isEqualTo(1);
        assertThat(redelivery.redelivered).containsExactly("new");
        assertThat(repository.findAbandonedPublications()).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({ "incomplete", "older-than", "failed" })
    void noResubmissionSubmitsWhatThePoliciesGiveUpOnAndRetainBeatsTheLimit(String resubmission) {
        // arrange
        DefaultEventPublicationRegistry registry = registry(repository, FakeEventsConfig.defaults().withAbandonAfter(2),
                BY_EVENT);
        create("vip", Status.FAILED, 9, 40);
        create("spam", Status.FAILED, 0, 30);
        create("tired", Status.FAILED, 2, 20);
        create("plain", Status.FAILED, 1, 10);

        // act
        int submitted = switch (resubmission) {
            case "incomplete" -> registry.resubmitIncompletePublications(p -> true);
            case "older-than" -> registry.resubmitIncompletePublicationsOlderThan(Duration.ofSeconds(1));
            default -> registry.resubmit(ResubmissionOptions.defaults());
        };

        // assert
        assertThat(submitted).isEqualTo(2);
        assertThat(redelivery.redelivered).containsExactly("vip", "plain");
        assertThat(Publications.events(repository.findByStatus(Status.FAILED))).containsExactly("spam", "tired");
    }

    @ParameterizedTest
    @CsvSource({ "1, ABANDONED, 2", "0, FAILED, 1" })
    void aPublicationThatCannotBeHandedOverCountsAnAttemptAndIsAbandonedAtTheLimit(int attempts, Status expected,
            int expectedAttempts) {
        // arrange
        DefaultEventPublicationRegistry registry = registry(repository, FakeEventsConfig.defaults().withAbandonAfter(2));
        create("boom", Status.FAILED, attempts, 10);

        // act
        int submitted = registry.resubmitIncompletePublications(p -> true);

        // assert
        assertThat(submitted).isZero();
        assertThat(Publications.single(repository.findByStatus(expected)).getCompletionAttempts())
                .isEqualTo(expectedAttempts);
    }

    @Test
    void aPublicationThatCannotBeHandedOverFailsWithOneMoreAttemptWithoutLimit() {
        // arrange
        DefaultEventPublicationRegistry registry = registry(repository, FakeEventsConfig.defaults());
        create("boom", Status.FAILED, 7, 10);

        // act
        int submitted = registry.resubmitIncompletePublications(p -> true);

        // assert
        assertThat(submitted).isZero();
        assertThat(Publications.single(repository.findByStatus(Status.FAILED)).getCompletionAttempts()).isEqualTo(8);
    }

    @Test
    void leavesAPublicationClaimedWhenItsAttemptCannotBeRecordedWithALimit() {
        // arrange
        UnmarkableRepository unmarkable = new UnmarkableRepository();
        DefaultEventPublicationRegistry registry = registry(unmarkable, FakeEventsConfig.defaults().withAbandonAfter(2));
        unmarkable.create(publication("boom", Status.FAILED, 1, 10));

        // act
        int submitted = registry.resubmitIncompletePublications(p -> true);

        // assert
        assertThat(submitted).isZero();
        assertThat(Publications.events(unmarkable.findByStatus(Status.RESUBMITTED))).containsExactly("boom");
    }

    @ParameterizedTest
    @ValueSource(strings = { "policy", "filter", "duration", "options" })
    void rejectsMissingArguments(String argument) {
        // arrange
        DefaultEventPublicationRegistry registry = registry(repository, FakeEventsConfig.defaults());

        // act & assert
        assertThatThrownBy(() -> {
            switch (argument) {
                case "policy" -> registry.applyAbandonPolicy(null);
                case "filter" -> registry.deleteAbandoned(null);
                case "duration" -> registry.deleteAbandonedOlderThan(null);
                default -> registry.resubmit(null);
            }
        }).isInstanceOf(NullPointerException.class).hasMessage(argument + " must not be null");
    }

    DefaultEventPublicationRegistry registry(EventPublicationRepository store, FakeEventsConfig config,
            AbandonPolicy... policies) {
        return new WorkerRegistry(store, new DirectTransactions(), config, clock, redelivery, List.of(policies));
    }

    TargetEventPublication create(String event, Status status, int attempts, int publishedSecondsAgo) {
        return repository.create(publication(event, status, attempts, publishedSecondsAgo));
    }

    static TargetEventPublication publication(String event, Status status, int attempts, int publishedSecondsAgo) {
        return TargetEventPublication.of(UUID.randomUUID(), new TckEvent(event), TckEvent.class.getName(),
                PublicationTargetIdentifier.of(LISTENER), NOW.minusSeconds(publishedSecondsAgo), Optional.empty(), status,
                attempts, Optional.empty());
    }
}
