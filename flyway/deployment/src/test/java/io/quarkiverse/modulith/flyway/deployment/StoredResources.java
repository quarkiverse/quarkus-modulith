package io.quarkiverse.modulith.flyway.deployment;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;

import org.flywaydb.core.api.ResourceProvider;
import org.flywaydb.core.api.resource.LoadableResource;

/**
 * The given migration files, whatever the locations are.
 */
public final class StoredResources implements ResourceProvider {

    private final List<LoadableResource> resources;

    public StoredResources(LoadableResource... resources) {
        this.resources = List.of(resources);
    }

    /**
     * @return the file of that name, {@code null} without one, which is how Flyway asks for the optional script
     *         configuration of a migration
     */
    @Override
    public LoadableResource getResource(String name) {
        return resources.stream().filter(resource -> resource.getAbsolutePath().equals(name)).findFirst().orElse(null);
    }

    @Override
    public Collection<LoadableResource> getResources(String prefix, String[] suffixes) {
        return resources.stream()
                .filter(resource -> resource.getFilename().startsWith(prefix))
                .filter(resource -> Arrays.stream(suffixes).anyMatch(resource.getFilename()::endsWith))
                .toList();
    }
}
