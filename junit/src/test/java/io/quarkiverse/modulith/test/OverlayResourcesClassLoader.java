package io.quarkiverse.modulith.test;

import java.io.IOException;
import java.net.URL;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.Map;

/**
 * A class loader that adds or replaces class path resources of its parent, for example an
 * {@code application.properties} or a service registration.
 */
class OverlayResourcesClassLoader extends ClassLoader {

    private final Map<String, URL> resources;

    OverlayResourcesClassLoader(ClassLoader parent, Map<String, URL> resources) {
        super(parent);
        this.resources = Map.copyOf(resources);
    }

    @Override
    public URL getResource(String name) {
        return resources.containsKey(name) ? resources.get(name) : super.getResource(name);
    }

    @Override
    public Enumeration<URL> getResources(String name) throws IOException {
        return resources.containsKey(name) ? Collections.enumeration(List.of(resources.get(name)))
                : super.getResources(name);
    }
}
