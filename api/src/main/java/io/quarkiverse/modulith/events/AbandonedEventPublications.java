package io.quarkiverse.modulith.events;

import java.time.Duration;
import java.util.List;
import java.util.function.Predicate;

/**
 * Access to the publications the registry gave up on, because an {@link AbandonPolicy} or
 * {@code quarkus.modulith.events.resubmission.abandon-after-attempts} said so. Resubmissions skip them, so they need
 * a decision: inspect, fix and delete them. Like Spring Modulith's {@code AbandonedEventPublications}.
 * <p>
 * Besides the publications with status {@link EventPublication.Status#ABANDONED}, this covers the failed
 * publications the policies abandon whose status was not updated: those a version before 2.2.0 left
 * {@code FAILED} at the attempt limit, and those of a store that cannot record the status.
 * {@link FailedEventPublications#applyAbandonPolicy()} records it for them.
 */
public interface AbandonedEventPublications {

    /**
     * @return the abandoned publications, oldest first
     */
    List<EventPublication> findAll();

    /**
     * Deletes the abandoned publications matching the filter.
     *
     * @return the number of deleted publications
     */
    int deletePublications(Predicate<EventPublication> filter);

    /**
     * Deletes the publications with status {@link EventPublication.Status#ABANDONED} that were abandoned before
     * {@code now - duration}. Implemented by the registry.
     *
     * @return the number of deleted publications
     * @throws UnsupportedOperationException in an implementation written before 2.2.0
     */
    default int deletePublicationsOlderThan(Duration duration) {
        throw new UnsupportedOperationException("Deleting abandoned publications by age is implemented by the event"
                + " publication registry");
    }
}
