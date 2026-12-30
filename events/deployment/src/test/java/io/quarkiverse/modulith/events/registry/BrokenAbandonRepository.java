package io.quarkiverse.modulith.events.registry;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import io.quarkiverse.modulith.events.EventPublication.Status;
import io.quarkiverse.modulith.events.tck.InMemoryEventPublicationRepository;

/**
 * A store that fails to record that a publication is abandoned, like a table whose status column rejects the value.
 */
final class BrokenAbandonRepository extends InMemoryEventPublicationRepository {

    @Override
    public boolean markAbandoned(UUID identifier, Instant abandonmentDate, Optional<Status> expectedStatus) {
        throw new IllegalStateException("value not permitted for column STATUS");
    }
}
