package io.quarkiverse.modulith.events.tck;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import io.quarkiverse.modulith.events.EventPublication.Status;
import io.quarkiverse.modulith.events.core.EventPublicationRepository;
import io.quarkiverse.modulith.events.core.PublicationTargetIdentifier;
import io.quarkiverse.modulith.events.core.TargetEventPublication;

/**
 * What the contracts about abandoned publications share. A store that records abandoned publications, by overriding
 * {@link EventPublicationRepository#markAbandoned}, extends {@link AbandonedPublicationsContract} for the
 * {@code update} completion mode, {@link DeleteModeAbandonedPublicationsContract} and
 * {@link ArchiveModeAbandonedPublicationsContract}. A store that does not leaves them out.
 */
public abstract class AbandonedPublicationsSupport {

    protected static final Instant T0 = Instant.parse("2026-01-01T10:00:00Z");
    protected static final PublicationTargetIdentifier LISTENER = PublicationTargetIdentifier.of("billing.on-order");
    protected static final Optional<Status> ANY_STATUS = Optional.empty();

    /**
     * @return the repository under test, in the completion mode of the contract, without publications
     */
    protected abstract EventPublicationRepository repository();

    protected TargetEventPublication create(String eventId, int secondsAfterT0) {
        return repository().create(TargetEventPublication.of(new TckEvent(eventId), LISTENER,
                T0.plusSeconds(secondsAfterT0)));
    }

    /**
     * @return a publication whose only delivery failed
     */
    protected TargetEventPublication createFailed(String eventId, int secondsAfterT0) {
        TargetEventPublication publication = create(eventId, secondsAfterT0);
        repository().markProcessing(publication.getIdentifier());
        repository().markFailed(publication.getIdentifier());
        return publication;
    }

    protected static List<String> events(List<TargetEventPublication> publications) {
        return Publications.events(publications);
    }
}
