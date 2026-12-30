package io.quarkiverse.modulith.events.externalization.runtime;

import java.util.UUID;

import io.quarkiverse.modulith.events.EventPublication.Status;

/**
 * Publications that run the given action right before a publication is marked abandoned: what another instance does
 * in the meantime, or a failure of the store.
 */
class HookedAbandonPublications extends ExternalizationPublications {

    private final Runnable beforeAbandoning;

    HookedAbandonPublications(Runnable beforeAbandoning) {
        this.beforeAbandoning = beforeAbandoning;
    }

    @Override
    public boolean markAbandoned(UUID publicationId, Status expectedStatus) {
        beforeAbandoning.run();
        return super.markAbandoned(publicationId, expectedStatus);
    }
}
