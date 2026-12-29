package io.quarkiverse.modulith.events.tck;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import io.quarkiverse.modulith.events.EventPublication.Status;
import io.quarkiverse.modulith.events.core.PageCriteria;
import io.quarkiverse.modulith.events.core.TargetEventPublication;

/**
 * The contract of a repository that records abandoned publications, in {@code archive} completion mode: an abandoned
 * publication moves to the archive with status {@code ABANDONED}, as in Spring Modulith 2.2, and every query about
 * abandoned publications reads the archive.
 */
public abstract class ArchiveModeAbandonedPublicationsContract extends AbandonedPublicationsSupport {

    @Test
    void abandonedPublicationsMoveToTheArchive() {
        // arrange
        TargetEventPublication abandoned = createFailed("gave-up", 0);
        TargetEventPublication completed = create("done", 1);
        create("open", 2);
        repository().markCompleted(completed.getIdentifier(), T0.plusSeconds(5));

        // act
        boolean moved = repository().markAbandoned(abandoned.getIdentifier(), T0.plusSeconds(6), ANY_STATUS);
        boolean again = repository().markAbandoned(abandoned.getIdentifier(), T0.plusSeconds(7), ANY_STATUS);

        // assert
        assertThat(moved).isTrue();
        assertThat(again).isFalse();
        assertThat(Publications.single(repository().findAbandonedPublications())).satisfies(p -> {
            assertThat(p.getIdentifier()).isEqualTo(abandoned.getIdentifier());
            assertThat(p.getEvent()).isEqualTo(new TckEvent("gave-up"));
            assertThat(p.getStatus()).isEqualTo(Status.ABANDONED);
            assertThat(p.getCompletionDate()).hasValue(T0.plusSeconds(6));
            assertThat(p.getCompletionAttempts()).isEqualTo(1);
        });
        assertThat(events(repository().findByStatus(Status.ABANDONED))).containsExactly("gave-up");
        assertThat(repository().countByStatus(Status.ABANDONED)).isEqualTo(1);
        assertThat(events(repository().findAbandonedPublications(PageCriteria.first(T0.plusSeconds(60), 10))))
                .containsExactly("gave-up");
        assertThat(events(repository().findCompletedPublications())).containsExactly("done");
        assertThat(events(repository().findCompletedPublications(PageCriteria.first(T0.plusSeconds(60), 10))))
                .containsExactly("done");
        assertThat(repository().countByStatus(Status.COMPLETED)).isEqualTo(1);
        assertThat(events(repository().findIncompletePublications())).containsExactly("open");
    }

    @Test
    void movesOnlyAPublicationInTheExpectedStatus() {
        // arrange
        TargetEventPublication failed = createFailed("failed", 0);

        // act
        boolean asProcessing = repository().markAbandoned(failed.getIdentifier(), T0.plusSeconds(5),
                Optional.of(Status.PROCESSING));
        List<String> afterMismatch = events(repository().findIncompletePublications());
        int archivedAfterMismatch = repository().findAbandonedPublications().size();
        boolean asFailed = repository().markAbandoned(failed.getIdentifier(), T0.plusSeconds(6),
                Optional.of(Status.FAILED));

        // assert
        assertThat(asProcessing).isFalse();
        assertThat(afterMismatch).containsExactly("failed");
        assertThat(archivedAfterMismatch).isZero();
        assertThat(asFailed).isTrue();
        assertThat(repository().findIncompletePublications()).isEmpty();
        assertThat(Publications.single(repository().findAbandonedPublications()).getCompletionDate())
                .hasValue(T0.plusSeconds(6));
    }

    @Test
    void noStatusUpdateChangesAnArchivedAbandonedPublication() {
        // arrange
        TargetEventPublication publication = createFailed("gave-up", 0);
        UUID id = publication.getIdentifier();
        repository().markAbandoned(id, T0.plusSeconds(5), ANY_STATUS);

        // act
        repository().markCompleted(id, T0.plusSeconds(30));
        repository().markFailed(id);
        boolean processing = repository().markProcessing(id);
        boolean claimed = repository().claim(id, Set.of(Status.PUBLISHED, Status.FAILED), T0.plusSeconds(3600),
                T0.plusSeconds(3600));

        // assert
        assertThat(processing).isFalse();
        assertThat(claimed).isFalse();
        assertThat(Publications.single(repository().findAbandonedPublications())).satisfies(p -> {
            assertThat(p.getStatus()).isEqualTo(Status.ABANDONED);
            assertThat(p.getCompletionDate()).hasValue(T0.plusSeconds(5));
        });
        assertThat(repository().findCompletedPublications()).isEmpty();
        assertThat(repository().findIncompletePublications()).isEmpty();
    }

    @Test
    void deletesAbandonedPublicationsFromTheArchive() {
        // arrange
        TargetEventPublication old = createFailed("old", 0);
        TargetEventPublication recent = createFailed("recent", 1);
        TargetEventPublication byId = createFailed("by-id", 2);
        TargetEventPublication completed = create("done", 3);
        repository().markAbandoned(old.getIdentifier(), T0.plusSeconds(10), ANY_STATUS);
        repository().markAbandoned(recent.getIdentifier(), T0.plusSeconds(30), ANY_STATUS);
        repository().markAbandoned(byId.getIdentifier(), T0.plusSeconds(30), ANY_STATUS);
        repository().markCompleted(completed.getIdentifier(), T0.plusSeconds(10));

        // act
        int deletedCompleted = repository().deleteCompletedPublicationsCompletedBefore(T0.plusSeconds(3600));
        repository().deleteCompletedPublications();
        int abandonedAfterCleanup = repository().countByStatus(Status.ABANDONED);
        int deletedBefore = repository().deleteAbandonedPublicationsBefore(T0.plusSeconds(20));
        int deletedById = repository().deletePublicationsCounting(List.of(byId.getIdentifier()));

        // assert
        assertThat(deletedCompleted).isEqualTo(1);
        assertThat(abandonedAfterCleanup).as("no delete of completed publications removes an abandoned one")
                .isEqualTo(3);
        assertThat(deletedBefore).isEqualTo(1);
        assertThat(deletedById).isEqualTo(1);
        assertThat(events(repository().findAbandonedPublications())).containsExactly("recent");
    }
}
