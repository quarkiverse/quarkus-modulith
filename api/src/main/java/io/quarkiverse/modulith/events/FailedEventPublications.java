package io.quarkiverse.modulith.events;

/**
 * Access to publications whose listener failed, to submit only those again or to give up on them. Provided by event
 * publication registries as a CDI bean.
 */
public interface FailedEventPublications {

    /**
     * Submits failed publications again, bounded by the options.
     *
     * @return the number of publications submitted
     */
    int resubmit(ResubmissionOptions options);

    /**
     * Applies the {@link AbandonPolicy} beans, and after them
     * {@code quarkus.modulith.events.resubmission.abandon-after-attempts}, to the publications that failed and to
     * those an instance that is gone left waiting, claimed or processing for longer than a resubmission waits before
     * it takes a publication over, and marks those they give up on {@link EventPublication.Status#ABANDONED}. A
     * publication that is being delivered is left alone, and so is one whose status changed in the meantime. A
     * delivery that runs longer than that takeover age counts as gone, as it does for resubmission.
     * <p>
     * The registry applies the policies by itself whenever a delivery fails. This method is for the publications that
     * failed before a policy or the limit existed: nothing abandons those until it is called. Implemented by the
     * registry.
     *
     * @return the number of publications abandoned
     * @throws UnsupportedOperationException in an implementation written before 2.2.0
     */
    default int applyAbandonPolicy() {
        throw new UnsupportedOperationException("Abandon policies are applied by the event publication registry");
    }

    /**
     * Like {@link #applyAbandonPolicy()} with the given policy in place of the {@link AbandonPolicy} beans.
     * {@code quarkus.modulith.events.resubmission.abandon-after-attempts} still decides where the policy answers
     * {@link AbandonPolicy.Decision#DEFAULT}. Implemented by the registry.
     *
     * @param policy the policy to apply, not {@code null}
     * @return the number of publications abandoned
     * @throws UnsupportedOperationException in an implementation written before 2.2.0
     */
    default int applyAbandonPolicy(AbandonPolicy policy) {
        throw new UnsupportedOperationException("Abandon policies are applied by the event publication registry");
    }
}
