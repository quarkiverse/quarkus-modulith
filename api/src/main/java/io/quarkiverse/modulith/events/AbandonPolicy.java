package io.quarkiverse.modulith.events;

/**
 * Decides whether a publication whose listener failed is given up on, {@link EventPublication.Status#ABANDONED},
 * instead of being submitted again, like Spring Modulith's {@code AbandonPolicy}. A policy rules on the publications
 * it knows about and leaves the others to the next policy, and in the end to
 * {@code quarkus.modulith.events.resubmission.abandon-after-attempts}, by answering {@link Decision#DEFAULT}.
 * <p>
 * Policies are CDI beans. With several, the one with the highest {@code jakarta.annotation.Priority} is asked first,
 * and the first answer other than {@link Decision#DEFAULT} counts. The registry asks when a delivery fails, before
 * every resubmission, and in {@link FailedEventPublications#applyAbandonPolicy()}, so a policy must be fast, must not
 * block and must not fail: an exception counts as {@link Decision#RETAIN} for that publication and is logged, so a
 * policy that keeps failing for a publication keeps it from ever being abandoned. A publication that was not
 * delivered yet is never asked about.
 */
@FunctionalInterface
public interface AbandonPolicy {

    /**
     * @param publication the publication, never {@code null}. Reading its event deserializes it, so prefer
     *        {@link EventPublication#getEventType()}, {@link EventPublication#getListenerId()} and
     *        {@link EventPublication#getCompletionAttempts()} where they are enough
     * @return the decision, never {@code null}
     */
    Decision shouldAbandon(EventPublication publication);

    /**
     * What a policy decides for one publication.
     */
    enum Decision {

        /**
         * The publication is abandoned: it is never submitted again.
         */
        ABANDON,

        /**
         * The publication is kept for resubmission, whatever the following policies and the attempt limit say.
         */
        RETAIN,

        /**
         * No decision: the next policy decides, and after the last one the attempt limit.
         */
        DEFAULT
    }
}
