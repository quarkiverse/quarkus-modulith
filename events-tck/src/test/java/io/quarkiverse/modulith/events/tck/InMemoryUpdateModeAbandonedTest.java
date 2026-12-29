package io.quarkiverse.modulith.events.tck;

import io.quarkiverse.modulith.events.config.EventsConfig.CompletionMode;
import io.quarkiverse.modulith.events.core.EventPublicationRepository;

class InMemoryUpdateModeAbandonedTest extends AbandonedPublicationsContract {

    private final InMemoryEventPublicationRepository repository = new InMemoryEventPublicationRepository(
            CompletionMode.UPDATE);

    @Override
    protected EventPublicationRepository repository() {
        return repository;
    }
}
