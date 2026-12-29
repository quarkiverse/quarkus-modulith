package io.quarkiverse.modulith.events.deployment.externalization;

import java.util.Comparator;
import java.util.List;
import java.util.Set;

import jakarta.enterprise.inject.AmbiguousResolutionException;
import jakarta.enterprise.inject.Default;

import org.jboss.jandex.AnnotationInstance;
import org.jboss.jandex.DotName;
import org.jboss.jandex.Type;

import io.quarkiverse.modulith.events.externalization.EventExternalizationTransport;
import io.quarkus.arc.processor.BeanInfo;
import io.quarkus.arc.processor.BeanResolver;

/**
 * Finds the transport beans events are sent through: the bean CDI injects for {@link EventExternalizationTransport},
 * or, where CDI would report an ambiguous dependency, every bean left after its rules: beans of the application
 * before the reserve beans of the transport extensions, and the highest priority among alternatives or reserve beans.
 */
final class TransportBeans {

    private static final DotName TRANSPORT = DotName.createSimple(EventExternalizationTransport.class);
    // without it every transport bean matches, whatever its qualifiers
    private static final AnnotationInstance DEFAULT = AnnotationInstance.builder(Default.class).build();

    private TransportBeans() {
    }

    /**
     * @return the transport beans no other transport bean wins against, sorted by bean class and identifier
     */
    static List<BeanInfo> resolve(BeanResolver resolver) {
        Set<BeanInfo> candidates = resolver.resolveBeans(Type.create(TRANSPORT, Type.Kind.CLASS), DEFAULT);
        return candidates.stream()
                .filter(candidate -> candidates.stream().noneMatch(other -> wins(resolver, other, candidate)))
                .sorted(Comparator.comparing((BeanInfo bean) -> bean.getBeanClass().toString())
                        .thenComparing(BeanInfo::getIdentifier))
                .toList();
    }

    /**
     * @return whether CDI injects the first bean when only the two are eligible
     */
    private static boolean wins(BeanResolver resolver, BeanInfo first, BeanInfo second) {
        if (first.equals(second)) {
            return false;
        }
        try {
            return first.equals(resolver.resolveAmbiguity(Set.of(first, second)));
        } catch (AmbiguousResolutionException e) {
            return false;
        }
    }
}
