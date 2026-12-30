package io.quarkiverse.modulith.events.registry;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import io.quarkiverse.modulith.events.EventPublication.Status;
import io.quarkiverse.modulith.events.tck.InMemoryEventPublicationRepository;

/**
 * A store written before 2.2.0, or on a structure without status: it cannot record that a publication is abandoned.
 */
final class StatusOnlyRepository extends InMemoryEventPublicationRepository {

    @Override
    public boolean markAbandoned(UUID identifier, Instant abandonmentDate, Optional<Status> expectedStatus) {
        return false;
    }
}
