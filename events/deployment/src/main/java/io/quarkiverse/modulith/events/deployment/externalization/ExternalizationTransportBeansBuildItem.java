package io.quarkiverse.modulith.events.deployment.externalization;

import java.util.List;

import io.quarkus.builder.item.SimpleBuildItem;

/**
 * The transport beans events are sent through, known once the beans are registered: one, or several when CDI would
 * find them ambiguous, in which case every event goes to all of them. Empty when externalization is not active.
 * Transport extensions use it to validate what their transport needs only when it is used.
 * <p>
 * Only class-based beans, producers and the synthetic beans registered before the bean registration phase are seen.
 * A transport an extension registers as a synthetic bean in that phase is not, and next to another transport CDI
 * reports it as an ambiguous dependency.
 */
public final class ExternalizationTransportBeansBuildItem extends SimpleBuildItem {

    private final List<String> beanClasses;

    public ExternalizationTransportBeansBuildItem(List<String> beanClasses) {
        this.beanClasses = List.copyOf(beanClasses);
    }

    /**
     * @return the bean classes of the transports, the declaring class for a producer, in the order events are handed
     *         to them
     */
    public List<String> getBeanClasses() {
        return beanClasses;
    }

    /**
     * @return whether events are sent through a transport bean declared by the given class
     */
    public boolean uses(String beanClass) {
        return beanClasses.contains(beanClass);
    }
}
