package io.quarkiverse.modulith.events.tck;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import io.quarkiverse.modulith.events.EventPublication.Status;
import io.quarkiverse.modulith.events.core.EventPublicationRepository;
import io.quarkiverse.modulith.events.core.FailedCriteria;
import io.quarkiverse.modulith.events.core.PageCriteria;
import io.quarkiverse.modulith.events.core.TargetEventPublication;

/**
 * The contract of a repository that records abandoned publications, in {@code update} completion mode: an abandoned
 * publication keeps its row with status {@code ABANDONED} and the instant it was abandoned as completion date, the
 * way Spring Modulith 2.2 stores it, and is neither incomplete nor completed.
 */
public abstract class AbandonedPublicationsContract extends AbandonedPublicationsSupport {

    private static final int CONTENDED = 20;
    private static final int RACE_TIMEOUT_SECONDS = 60;

    /**
     * Writes an incomplete publication of a {@link TckEvent} with the given id for {@link #LISTENER}, published at
     * {@link #T0}, without status, the way Spring Modulith 1.x left it. Stores that can hold such rows override this.
     *
     * @return the identifier of the publication, empty in a store that cannot hold a publication without status
     */
    protected Optional<UUID> insertWithoutStatus(String eventId) {
        return Optional.empty();
    }

    @Test
    void abandonsAnIncompletePublicationKeepingItsAttempts() {
        // arrange
        TargetEventPublication publication = createFailed("gave-up", 0);
        create("open", 1);

        // act
        boolean abandoned = repository().markAbandoned(publication.getIdentifier(), T0.plusSeconds(5), ANY_STATUS);

        // assert
        assertThat(abandoned).isTrue();
        assertThat(Publications.single(repository().findAbandonedPublications())).satisfies(p -> {
            assertThat(p.getIdentifier()).isEqualTo(publication.getIdentifier());
            assertThat(p.getEvent()).isEqualTo(new TckEvent("gave-up"));
            assertThat(p.getTargetIdentifier()).isEqualTo(LISTENER);
            assertThat(p.getStatus()).isEqualTo(Status.ABANDONED);
            assertThat(p.getStatus().isTerminal()).isTrue();
            assertThat(p.getCompletionDate()).hasValue(T0.plusSeconds(5));
            assertThat(p.getCompletionAttempts()).isEqualTo(1);
        });
        assertThat(events(repository().findByStatus(Status.ABANDONED))).containsExactly("gave-up");
        assertThat(repository().countByStatus(Status.ABANDONED)).isEqualTo(1);
        assertThat(events(repository().findIncompletePublications())).containsExactly("open");
        assertThat(events(repository().findIncompletePublicationsPublishedBefore(T0.plusSeconds(60))))
                .containsExactly("open");
        assertThat(events(repository().findIncompletePublications(PageCriteria.first(T0.plusSeconds(60), 10))))
                .containsExactly("open");
        assertThat(repository().findIncompletePublication(publication.getIdentifier())).isEmpty();
        assertThat(repository().findIncompletePublicationsByEventAndTargetIdentifier(new TckEvent("gave-up"), LISTENER))
                .isEmpty();
        assertThat(repository().countByStatus(Status.FAILED)).isZero();
    }

    @Test
    void anAbandonedPublicationIsNotCompleted() {
        // arrange
        TargetEventPublication abandoned = createFailed("gave-up", 0);
        TargetEventPublication completed = create("done", 1);
        repository().markCompleted(completed.getIdentifier(), T0.plusSeconds(5));
        repository().markAbandoned(abandoned.getIdentifier(), T0.plusSeconds(5), ANY_STATUS);

        // act
        List<TargetEventPublication> found = repository().findCompletedPublications();
        List<TargetEventPublication> page = repository().findCompletedPublications(
                PageCriteria.first(T0.plusSeconds(60), 10));
        List<TargetEventPublication> byStatus = repository().findByStatus(Status.COMPLETED);
        int count = repository().countByStatus(Status.COMPLETED);
        int deletedBefore = repository().deleteCompletedPublicationsCompletedBefore(T0.plusSeconds(60));
        repository().deleteCompletedPublicationsBefore(T0.plusSeconds(60));
        repository().deleteCompletedPublications();

        // assert
        assertThat(events(found)).containsExactly("done");
        assertThat(events(page)).containsExactly("done");
        assertThat(events(byStatus)).containsExactly("done");
        assertThat(count).isEqualTo(1);
        assertThat(deletedBefore).isEqualTo(1);
        assertThat(events(repository().findAbandonedPublications()))
                .as("no delete of completed publications removes an abandoned one").containsExactly("gave-up");
    }

    @Test
    void abandonsOnlyAPublicationInTheExpectedStatus() {
        // arrange
        TargetEventPublication failed = createFailed("failed", 0);
        TargetEventPublication published = create("published", 1);
        TargetEventPublication processing = create("processing", 2);
        TargetEventPublication claimed = create("claimed", 3);
        repository().markProcessing(processing.getIdentifier());
        repository().claim(claimed.getIdentifier(), Set.of(Status.PUBLISHED), T0, T0.plusSeconds(4));

        // act
        boolean failedAsProcessing = repository().markAbandoned(failed.getIdentifier(), T0.plusSeconds(9),
                Optional.of(Status.PROCESSING));
        boolean processingAsFailed = repository().markAbandoned(processing.getIdentifier(), T0.plusSeconds(9),
                Optional.of(Status.FAILED));
        boolean claimedAsPublished = repository().markAbandoned(claimed.getIdentifier(), T0.plusSeconds(9),
                Optional.of(Status.PUBLISHED));
        List<String> untouched = events(repository().findIncompletePublications());
        boolean failedAsFailed = repository().markAbandoned(failed.getIdentifier(), T0.plusSeconds(10),
                Optional.of(Status.FAILED));
        boolean publishedAsPublished = repository().markAbandoned(published.getIdentifier(), T0.plusSeconds(10),
                Optional.of(Status.PUBLISHED));
        boolean processingAsProcessing = repository().markAbandoned(processing.getIdentifier(), T0.plusSeconds(10),
                Optional.of(Status.PROCESSING));
        boolean claimedAsResubmitted = repository().markAbandoned(claimed.getIdentifier(), T0.plusSeconds(10),
                Optional.of(Status.RESUBMITTED));

        // assert
        assertThat(List.of(failedAsProcessing, processingAsFailed, claimedAsPublished)).containsOnly(false);
        assertThat(untouched).containsExactly("failed", "published", "processing", "claimed");
        assertThat(List.of(failedAsFailed, publishedAsPublished, processingAsProcessing, claimedAsResubmitted))
                .containsOnly(true);
        assertThat(repository().findIncompletePublications()).isEmpty();
        assertThat(repository().findAbandonedPublications()).extracting(p -> ((TckEvent) p.getEvent()).id(),
                p -> p.getCompletionDate().orElseThrow()).containsExactly(
                        tuple("failed", T0.plusSeconds(10)),
                        tuple("published", T0.plusSeconds(10)),
                        tuple("processing", T0.plusSeconds(10)),
                        tuple("claimed", T0.plusSeconds(10)));
    }

    @Test
    void neverAbandonsACompletedAnAbandonedOrAnUnknownPublication() {
        // arrange
        TargetEventPublication completed = create("done", 0);
        TargetEventPublication abandoned = createFailed("gave-up", 1);
        repository().markCompleted(completed.getIdentifier(), T0.plusSeconds(5));
        repository().markAbandoned(abandoned.getIdentifier(), T0.plusSeconds(5), ANY_STATUS);

        // act
        boolean completedOne = repository().markAbandoned(completed.getIdentifier(), T0.plusSeconds(9), ANY_STATUS);
        boolean completedOneAsCompleted = repository().markAbandoned(completed.getIdentifier(), T0.plusSeconds(9),
                Optional.of(Status.COMPLETED));
        boolean abandonedOne = repository().markAbandoned(abandoned.getIdentifier(), T0.plusSeconds(9), ANY_STATUS);
        boolean abandonedOneAsAbandoned = repository().markAbandoned(abandoned.getIdentifier(), T0.plusSeconds(9),
                Optional.of(Status.ABANDONED));
        boolean unknown = repository().markAbandoned(UUID.randomUUID(), T0.plusSeconds(9), ANY_STATUS);

        // assert
        assertThat(List.of(completedOne, completedOneAsCompleted, abandonedOne, abandonedOneAsAbandoned, unknown))
                .containsOnly(false);
        assertThat(Publications.single(repository().findCompletedPublications()).getCompletionDate())
                .hasValue(T0.plusSeconds(5));
        assertThat(Publications.single(repository().findAbandonedPublications()).getCompletionDate())
                .hasValue(T0.plusSeconds(5));
    }

    @Test
    void noStatusUpdateChangesAnAbandonedPublication() {
        // arrange
        TargetEventPublication publication = createFailed("gave-up", 0);
        UUID id = publication.getIdentifier();
        repository().markAbandoned(id, T0.plusSeconds(5), ANY_STATUS);

        // act
        boolean processing = repository().markProcessing(id);
        boolean resubmitted = repository().markResubmitted(id, T0.plusSeconds(20));
        boolean claimed = repository().claim(id, Set.of(Status.PUBLISHED, Status.FAILED), T0.plusSeconds(3600),
                T0.plusSeconds(3600));
        repository().markFailed(id);
        repository().markCompleted(id, T0.plusSeconds(30));
        int stale = repository().markStalePublicationsFailed(Status.PROCESSING, T0.plusSeconds(3600));

        // assert
        assertThat(List.of(processing, resubmitted, claimed)).containsOnly(false);
        assertThat(stale).isZero();
        assertThat(Publications.single(repository().findAbandonedPublications())).satisfies(p -> {
            assertThat(p.getStatus()).isEqualTo(Status.ABANDONED);
            assertThat(p.getCompletionDate()).hasValue(T0.plusSeconds(5));
            assertThat(p.getCompletionAttempts()).isEqualTo(1);
            assertThat(p.getLastResubmissionDate()).isEmpty();
        });
        assertThat(repository().findIncompletePublications()).isEmpty();
        assertThat(repository().findCompletedPublications()).isEmpty();
        assertThat(repository().findFailedPublications(FailedCriteria.all()))
                .isEmpty();
    }

    @Test
    void readsAbandonedPublicationsPageByPage() {
        // arrange
        for (int i = 0; i < 5; i++) {
            TargetEventPublication publication = createFailed("e-" + i, i);
            repository().markAbandoned(publication.getIdentifier(), T0.plusSeconds(60), ANY_STATUS);
        }
        create("open", 9);
        PageCriteria first = PageCriteria.first(T0.plusSeconds(4), 2);

        // act
        List<TargetEventPublication> firstPage = repository().findAbandonedPublications(first);
        List<TargetEventPublication> secondPage = repository().findAbandonedPublications(first.next(firstPage.get(1)));
        List<TargetEventPublication> lastPage = repository().findAbandonedPublications(first.next(secondPage.get(1)));

        // assert
        assertThat(events(firstPage)).containsExactly("e-0", "e-1");
        assertThat(events(secondPage)).containsExactly("e-2", "e-3");
        assertThat(lastPage).as("e-4 is not published before the bound").isEmpty();
    }

    @Test
    void deletesAbandonedPublicationsAbandonedBeforeAnInstant() {
        // arrange
        TargetEventPublication old = createFailed("old", 0);
        TargetEventPublication recent = createFailed("recent", 1);
        TargetEventPublication completed = create("done", 2);
        createFailed("failed", 3);
        repository().markAbandoned(old.getIdentifier(), T0.plusSeconds(10), ANY_STATUS);
        repository().markAbandoned(recent.getIdentifier(), T0.plusSeconds(30), ANY_STATUS);
        repository().markCompleted(completed.getIdentifier(), T0.plusSeconds(10));

        // act
        int none = repository().deleteAbandonedPublicationsBefore(T0.plusSeconds(10));
        int deleted = repository().deleteAbandonedPublicationsBefore(T0.plusSeconds(20));

        // assert
        assertThat(none).as("the bound is exclusive").isZero();
        assertThat(deleted).isEqualTo(1);
        assertThat(events(repository().findAbandonedPublications())).containsExactly("recent");
        assertThat(events(repository().findCompletedPublications())).containsExactly("done");
        assertThat(events(repository().findIncompletePublications())).containsExactly("failed");
    }

    @Test
    void deletesAbandonedPublicationsByIdentifier() {
        // arrange
        TargetEventPublication deleted = createFailed("deleted", 0);
        TargetEventPublication kept = createFailed("kept", 1);
        repository().markAbandoned(deleted.getIdentifier(), T0.plusSeconds(5), ANY_STATUS);
        repository().markAbandoned(kept.getIdentifier(), T0.plusSeconds(5), ANY_STATUS);

        // act
        int count = repository().deletePublicationsCounting(List.of(deleted.getIdentifier()));

        // assert
        assertThat(count).isEqualTo(1);
        assertThat(events(repository().findAbandonedPublications())).containsExactly("kept");
    }

    @Test
    void readsOneIncompletePublicationByIdentifier() {
        // arrange
        TargetEventPublication failed = createFailed("failed", 0);
        TargetEventPublication completed = create("done", 1);
        repository().markCompleted(completed.getIdentifier(), T0.plusSeconds(5));

        // act
        Optional<TargetEventPublication> found = repository().findIncompletePublication(failed.getIdentifier());
        Optional<TargetEventPublication> completedOne = repository().findIncompletePublication(completed.getIdentifier());
        Optional<TargetEventPublication> unknown = repository().findIncompletePublication(UUID.randomUUID());

        // assert
        assertThat(found).hasValueSatisfying(p -> {
            assertThat(p.getIdentifier()).isEqualTo(failed.getIdentifier());
            assertThat(p.getEvent()).isEqualTo(new TckEvent("failed"));
            assertThat(p.getStatus()).isEqualTo(Status.FAILED);
            assertThat(p.getCompletionAttempts()).isEqualTo(1);
        });
        assertThat(completedOne).isEmpty();
        assertThat(unknown).isEmpty();
    }

    /**
     * Two callers decide about the same failed publications at the same instant, one abandoning each and one claiming
     * it for a resubmission, each in a transaction of its own on a thread of its own. The conditional update lets
     * exactly one of them win each publication, whichever comes first, and the other one finds nothing to update.
     */
    @Test
    void exactlyOneOfAnAbandonAndAConcurrentClaimWinsAPublication() throws Exception {
        // arrange
        List<UUID> ids = new ArrayList<>();
        for (int i = 0; i < CONTENDED; i++) {
            ids.add(createFailed("contended-" + i, i).getIdentifier());
        }
        EventPublicationRepository repository = repository();
        ExecutorService threads = Executors.newFixedThreadPool(2);
        List<Boolean> abandoned = new ArrayList<>();
        List<Boolean> claimed = new ArrayList<>();

        // act
        try {
            for (UUID id : ids) {
                CyclicBarrier start = new CyclicBarrier(2);
                Future<Boolean> abandon = threads.submit(() -> wins(start,
                        () -> repository.markAbandoned(id, T0.plusSeconds(600), Optional.of(Status.FAILED))));
                Future<Boolean> claim = threads.submit(() -> wins(start,
                        () -> repository.claim(id, Set.of(Status.FAILED), T0, T0.plusSeconds(600))));
                abandoned.add(abandon.get(RACE_TIMEOUT_SECONDS, TimeUnit.SECONDS));
                claimed.add(claim.get(RACE_TIMEOUT_SECONDS, TimeUnit.SECONDS));
            }
        } finally {
            threads.shutdownNow();
        }

        // assert
        for (int i = 0; i < CONTENDED; i++) {
            assertThat(abandoned.get(i)).as("publication %d has one winner", i).isNotEqualTo(claimed.get(i));
        }
        List<UUID> expectedAbandoned = IntStream.range(0, CONTENDED).filter(abandoned::get).mapToObj(ids::get).toList();
        List<UUID> expectedClaimed = IntStream.range(0, CONTENDED).filter(claimed::get).mapToObj(ids::get).toList();
        assertThat(repository.findAbandonedPublications()).extracting(TargetEventPublication::getIdentifier)
                .containsExactlyInAnyOrderElementsOf(expectedAbandoned);
        assertThat(repository.findByStatus(Status.RESUBMITTED)).extracting(TargetEventPublication::getIdentifier)
                .containsExactlyInAnyOrderElementsOf(expectedClaimed);
        assertThat(repository.countByStatus(Status.FAILED)).isZero();
    }

    private static boolean wins(CyclicBarrier start, BooleanSupplier update) throws Exception {
        start.await(RACE_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        return update.getAsBoolean();
    }

    @Test
    void abandonsAnIncompleteRowWithoutStatusAsAFailedOne() {
        // arrange
        Optional<UUID> inserted = insertWithoutStatus("legacy");
        assumeTrue(inserted.isPresent(), "the store cannot hold a publication without status");
        UUID id = inserted.orElseThrow();

        // act
        boolean asProcessing = repository().markAbandoned(id, T0.plusSeconds(5), Optional.of(Status.PROCESSING));
        boolean asFailed = repository().markAbandoned(id, T0.plusSeconds(6), Optional.of(Status.FAILED));

        // assert
        assertThat(asProcessing).isFalse();
        assertThat(asFailed).isTrue();
        assertThat(Publications.single(repository().findAbandonedPublications())).satisfies(p -> {
            assertThat(p.getIdentifier()).isEqualTo(id);
            assertThat(p.getStatus()).isEqualTo(Status.ABANDONED);
            assertThat(p.getCompletionDate()).hasValue(T0.plusSeconds(6));
        });
    }
}
