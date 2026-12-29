package io.quarkiverse.modulith.events.tck;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import io.quarkiverse.modulith.events.EventPublication.Status;
import io.quarkiverse.modulith.events.core.PageCriteria;
import io.quarkiverse.modulith.events.core.PublicationTargetIdentifier;
import io.quarkiverse.modulith.events.core.TargetEventPublication;

/**
 * A store written before 2.2.0 overrides none of the methods about abandoned publications: it abandons nothing and
 * has no abandoned publications.
 */
class NoAbandonedPublicationsTest {

    static final Instant T0 = Instant.parse("2026-01-01T10:00:00Z");

    final AbstractMethodsOnlyRepository repository = new AbstractMethodsOnlyRepository();

    @Test
    void aStoreThatDoesNotRecordAbandonedPublicationsLeavesThemIncomplete() {
        // arrange
        TargetEventPublication publication = repository.create(TargetEventPublication.of(new TckEvent("e-1"),
                PublicationTargetIdentifier.of("billing.on-order"), T0));
        repository.markFailed(publication.getIdentifier());

        // act
        boolean abandoned = repository.markAbandoned(publication.getIdentifier(), T0.plusSeconds(5), Optional.empty());
        List<TargetEventPublication> found = repository.findAbandonedPublications();
        List<TargetEventPublication> page = repository.findAbandonedPublications(PageCriteria.first(Instant.MAX, 10));
        int deleted = repository.deleteAbandonedPublicationsBefore(Instant.MAX);
        Optional<TargetEventPublication> read = repository.findIncompletePublication(publication.getIdentifier());

        // assert
        assertThat(abandoned).isFalse();
        assertThat(found).isEmpty();
        assertThat(page).isEmpty();
        assertThat(deleted).isZero();
        assertThat(read).hasValueSatisfying(p -> assertThat(p.getStatus()).isEqualTo(Status.FAILED));
    }
}
