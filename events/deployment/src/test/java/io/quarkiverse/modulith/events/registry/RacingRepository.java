package io.quarkiverse.modulith.events.registry;

import java.util.List;
import java.util.function.Consumer;

import io.quarkiverse.modulith.events.core.EventPublicationRepository;
import io.quarkiverse.modulith.events.core.PageCriteria;
import io.quarkiverse.modulith.events.core.TargetEventPublication;
import io.quarkiverse.modulith.events.tck.InMemoryEventPublicationRepository;

/**
 * Lets another instance change publications right after this one read a page of incomplete publications.
 */
final class RacingRepository extends InMemoryEventPublicationRepository {

    private final Consumer<EventPublicationRepository> otherInstance;

    RacingRepository(Consumer<EventPublicationRepository> otherInstance) {
        this.otherInstance = otherInstance;
    }

    @Override
    public List<TargetEventPublication> findIncompletePublications(PageCriteria criteria) {
        List<TargetEventPublication> page = super.findIncompletePublications(criteria);
        otherInstance.accept(this);
        return page;
    }
}
