package io.quarkiverse.modulith.events.tck;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import io.quarkiverse.modulith.events.EventPublication.Status;
import io.quarkiverse.modulith.events.core.TargetEventPublication;

/**
 * The contract of a repository that records abandoned publications, in {@code delete} completion mode: abandoning a
 * publication removes it, as Spring Modulith 2.2 does.
 */
public abstract class DeleteModeAbandonedPublicationsContract extends AbandonedPublicationsSupport {

    @Test
    void abandoningRemovesThePublication() {
        // arrange
        TargetEventPublication publication = createFailed("gave-up", 0);
        create("open", 1);

        // act
        boolean abandoned = repository().markAbandoned(publication.getIdentifier(), T0.plusSeconds(5), ANY_STATUS);
        boolean again = repository().markAbandoned(publication.getIdentifier(), T0.plusSeconds(6), ANY_STATUS);

        // assert
        assertThat(abandoned).isTrue();
        assertThat(again).isFalse();
        assertThat(events(repository().findIncompletePublications())).containsExactly("open");
        assertThat(repository().findAbandonedPublications()).isEmpty();
        assertThat(repository().findByStatus(Status.ABANDONED)).isEmpty();
        assertThat(repository().countByStatus(Status.ABANDONED)).isZero();
        assertThat(repository().findCompletedPublications()).isEmpty();
        assertThat(repository().deleteAbandonedPublicationsBefore(T0.plusSeconds(3600))).isZero();
    }

    @Test
    void removesOnlyAPublicationInTheExpectedStatus() {
        // arrange
        TargetEventPublication failed = createFailed("failed", 0);

        // act
        boolean asProcessing = repository().markAbandoned(failed.getIdentifier(), T0.plusSeconds(5),
                Optional.of(Status.PROCESSING));
        int afterMismatch = repository().findIncompletePublications().size();
        boolean asFailed = repository().markAbandoned(failed.getIdentifier(), T0.plusSeconds(5),
                Optional.of(Status.FAILED));

        // assert
        assertThat(asProcessing).isFalse();
        assertThat(afterMismatch).isEqualTo(1);
        assertThat(asFailed).isTrue();
        assertThat(repository().findIncompletePublications()).isEmpty();
    }
}
