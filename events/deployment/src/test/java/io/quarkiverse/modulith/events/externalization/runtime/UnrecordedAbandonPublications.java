package io.quarkiverse.modulith.events.externalization.runtime;

import java.util.UUID;

import io.quarkiverse.modulith.events.EventPublication.Status;

/**
 * Publications of a store that does not record abandoned publications, as one written before 2.2.0.
 */
class UnrecordedAbandonPublications extends ExternalizationPublications {

    @Override
    public boolean markAbandoned(UUID publicationId, Status expectedStatus) {
        return false;
    }
}
