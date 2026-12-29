package io.quarkiverse.modulith.events.registry;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import io.quarkiverse.modulith.events.core.TargetEventPublication;
import io.quarkiverse.modulith.events.tck.InMemoryEventPublicationRepository;

/**
 * Counts how often a single publication is read.
 */
final class ReadCountingRepository extends InMemoryEventPublicationRepository {

    final AtomicInteger reads = new AtomicInteger();

    @Override
    public Optional<TargetEventPublication> findIncompletePublication(UUID identifier) {
        reads.incrementAndGet();
        return super.findIncompletePublication(identifier);
    }
}
