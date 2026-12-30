package io.quarkiverse.modulith.events.tck;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import io.quarkiverse.modulith.events.EventPublication.Status;
import io.quarkiverse.modulith.events.core.EventPublicationRepository;
import io.quarkiverse.modulith.events.core.FailedCriteria;
import io.quarkiverse.modulith.events.core.PageCriteria;
import io.quarkiverse.modulith.events.core.PublicationTargetIdentifier;
import io.quarkiverse.modulith.events.core.TargetEventPublication;

/**
 * The contract of {@link EventPublicationRepository} for a row whose status this version does not know, as a newer
 * version sharing the table may write it. Reading such a row never fails: it reads like a row without status, and
 * nothing the registry does by status touches it. Stores that keep the status as text extend this class, in
 * completion mode {@code update}, and write the rows in {@link #insertWithStatus}.
 */
public abstract class UnknownStatusContract {

    protected static final Instant T0 = Instant.parse("2026-01-01T10:00:00Z");
    protected static final PublicationTargetIdentifier LISTENER = PublicationTargetIdentifier.of("billing.on-order");
    protected static final String UNKNOWN = "SUPERSEDED";

    private static final Instant LATER = T0.plusSeconds(3600);

    /**
     * @return the repository under test, in completion mode {@code update}, without publications
     */
    protected abstract EventPublicationRepository repository();

    /**
     * Writes a publication of a {@link TckEvent} with the given id for {@link #LISTENER}, published at {@link #T0},
     * with the given status.
     *
     * @param completionDate the completion date, empty for an incomplete publication
     * @return the identifier of the publication
     */
    protected abstract UUID insertWithStatus(String eventId, String status, Optional<Instant> completionDate);

    /**
     * @return whether the store takes a publication with a completion date and an unknown status as completed, as
     *         the stores do whose completed publications are those with a completion date that are not abandoned.
     *         {@code false} for a store whose completed publications have the status {@code COMPLETED} or none: it
     *         takes such a publication as neither completed nor incomplete
     */
    protected abstract boolean readsADatedUnknownStatusAsCompleted();

    @Test
    void readsAnIncompleteRowWithAnUnknownStatusAsFailed() {
        // arrange
        UUID id = insertWithStatus("future", UNKNOWN, Optional.empty());
        repository().create(TargetEventPublication.of(new TckEvent("published"), LISTENER, T0.plusSeconds(1)));

        // act
        List<TargetEventPublication> incomplete = repository().findIncompletePublications();
        List<TargetEventPublication> page = repository().findIncompletePublications(PageCriteria.first(LATER, 10));
        Optional<TargetEventPublication> one = repository().findIncompletePublication(id);

        // assert
        assertThat(Publications.events(incomplete)).containsExactly("future", "published");
        assertThat(Publications.events(page)).containsExactly("future", "published");
        assertThat(incomplete.get(0).getStatus()).isEqualTo(Status.FAILED);
        assertThat(one).hasValueSatisfying(p -> {
            assertThat(p.getStatus()).isEqualTo(Status.FAILED);
            assertThat(p.getEvent()).isEqualTo(new TckEvent("future"));
        });
    }

    @Test
    void nothingTheRegistryDoesByStatusTouchesARowWithAnUnknownStatus() {
        // arrange
        UUID id = insertWithStatus("future", UNKNOWN, Optional.empty());

        // act
        boolean claimed = repository().claim(id, Set.of(Status.PUBLISHED, Status.FAILED), LATER, LATER);
        boolean abandoned = repository().markAbandoned(id, LATER, Optional.of(Status.FAILED));
        List<TargetEventPublication> failed = repository().findFailedPublications(new FailedCriteria(10, LATER));
        List<TargetEventPublication> failedByStatus = repository().findByStatus(Status.FAILED);
        int failedCount = repository().countByStatus(Status.FAILED);
        int stale = repository().markStalePublicationsFailed(Status.PUBLISHED, LATER)
                + repository().markStalePublicationsFailed(Status.PROCESSING, LATER)
                + repository().markStalePublicationsFailed(Status.RESUBMITTED, LATER);

        // assert
        assertThat(claimed).isFalse();
        assertThat(abandoned).isFalse();
        assertThat(failed).isEmpty();
        assertThat(failedByStatus).isEmpty();
        assertThat(failedCount).isZero();
        assertThat(stale).isZero();
        assertThat(Publications.single(repository().findIncompletePublications()).getLastResubmissionDate()).isEmpty();
    }

    @Test
    void aDatedRowWithAnUnknownStatusIsNeitherIncompleteNorAbandoned() {
        // arrange
        insertWithStatus("future", UNKNOWN, Optional.of(T0.plusSeconds(5)));

        // act
        List<TargetEventPublication> incomplete = repository().findIncompletePublications();
        List<TargetEventPublication> abandoned = repository().findAbandonedPublications();
        List<TargetEventPublication> completed = repository().findCompletedPublications();

        // assert
        assertThat(incomplete).isEmpty();
        assertThat(abandoned).isEmpty();
        assertThat(completed).extracting(TargetEventPublication::getStatus)
                .containsExactlyElementsOf(readsADatedUnknownStatusAsCompleted() ? List.of(Status.COMPLETED) : List.of());
    }
}
