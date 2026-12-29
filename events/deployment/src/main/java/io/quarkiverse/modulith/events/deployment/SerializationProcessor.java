package io.quarkiverse.modulith.events.deployment;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import jakarta.inject.Singleton;

import org.jboss.jandex.DotName;
import org.jboss.jandex.IndexView;

import io.quarkiverse.modulith.deployment.ModuleListenersBuildItem;
import io.quarkiverse.modulith.events.EventExternalizationConfiguration;
import io.quarkiverse.modulith.events.core.EventSerializer;
import io.quarkiverse.modulith.events.deployment.externalization.ExternalizedTypeBuildItem;
import io.quarkiverse.modulith.events.deployment.externalization.ObservedEventTypesBuildItem;
import io.quarkiverse.modulith.events.runtime.EventTypeGuard;
import io.quarkiverse.modulith.events.runtime.ListenedEventTypes;
import io.quarkiverse.modulith.runtime.events.ListenerData;
import io.quarkus.arc.deployment.AdditionalBeanBuildItem;
import io.quarkus.arc.deployment.BeanRegistrationPhaseBuildItem;
import io.quarkus.arc.deployment.SyntheticBeanBuildItem;
import io.quarkus.core.Phase;
import io.quarkus.core.deployment.service.ServiceRegistrar;
import io.quarkus.deployment.Capabilities;
import io.quarkus.deployment.annotations.BuildProducer;
import io.quarkus.deployment.annotations.BuildStep;
import io.quarkus.deployment.builditem.CombinedIndexBuildItem;
import io.quarkus.runtime.configuration.ConfigurationException;

/**
 * Build steps of event serialization: the default {@code EventSerializer} bean and the guard of stored event types.
 */
class SerializationProcessor {

    private static final DotName SERIALIZER = DotName.createSimple(EventSerializer.class);
    private static final DotName CONFIGURATION = DotName.createSimple(EventExternalizationConfiguration.class);
    private static final String PROPERTY = "quarkus.modulith.events.serializer";

    /**
     * Registers the serializer of the selected JSON library only, and by name: the class of the other one links
     * against a library that may not be part of the application.
     */
    @BuildStep
    void serializer(SerializationBuildTimeConfig config, Capabilities capabilities, CombinedIndexBuildItem index,
            BuildProducer<AdditionalBeanBuildItem> beans) {
        select(config.serializer(), capabilities::isPresent, hasApplicationSerializer(index.getIndex()))
                .map(kind -> AdditionalBeanBuildItem.builder()
                        .addBeanClass(kind.beanClass())
                        // injected by the stores and transports of other extensions, and replaceable by the application
                        .setUnremovable()
                        .build())
                .ifPresent(beans::produce);
    }

    /**
     * @param capability whether a capability is present
     * @param applicationSerializer whether the application implements {@code EventSerializer} itself
     * @return the serializer to register, empty when the application brings its own and no JSON library
     * @throws ConfigurationException if the configured library, or with {@code auto} every library, is missing
     */
    static Optional<EventSerializerKind> select(EventSerializerKind configured, Predicate<String> capability,
            boolean applicationSerializer) {
        if (configured != EventSerializerKind.AUTO) {
            if (!capability.test(configured.capability())) {
                throw new ConfigurationException(PROPERTY + "=" + configured.name().toLowerCase(Locale.ROOT)
                        + " needs the " + configured.extension() + " extension, which is not part of the application:"
                        + " add io.quarkus:" + configured.extension() + ", or set the property to auto",
                        Set.of(PROPERTY));
            }
            return Optional.of(configured);
        }
        Optional<EventSerializerKind> present = Stream.of(EventSerializerKind.JACKSON, EventSerializerKind.JSONB)
                .filter(kind -> capability.test(kind.capability()))
                .findFirst();
        if (present.isEmpty() && !applicationSerializer) {
            throw new ConfigurationException("Quarkus Modulith serializes events to JSON and found no JSON library: add"
                    + " io.quarkus:" + EventSerializerKind.JACKSON.extension() + " or io.quarkus:"
                    + EventSerializerKind.JSONB.extension() + ", or declare an EventSerializer bean", Set.of(PROPERTY));
        }
        return present;
    }

    static boolean hasApplicationSerializer(IndexView index) {
        return !index.getAllKnownImplementations(SERIALIZER).isEmpty();
    }

    /**
     * {@code EventTypes}, a static helper every store calls, looks the guard up in the container, so it is never
     * injected and must not be removed.
     */
    @BuildStep
    AdditionalBeanBuildItem eventTypeGuard() {
        return AdditionalBeanBuildItem.unremovableOf(EventTypeGuard.class);
    }

    /**
     * Records the event types that can legitimately be stored: the registry only stores events it delivers to a module
     * listener, to a routed CDI observer (both are in the listener table) or to event externalization. The default
     * externalization configuration only selects the annotated types. A configuration bean of the application can
     * select any event externalization observes, which is every event when a bean injects {@code Event<Object>}.
     */
    @BuildStep
    void listenedEventTypes(ModuleListenersBuildItem listeners, ObservedEventTypesBuildItem observed,
            List<ExternalizedTypeBuildItem> externalized, BeanRegistrationPhaseBuildItem registration,
            ServiceRegistrar services, BuildProducer<SyntheticBeanBuildItem> syntheticBeans) {
        boolean applicationConfiguration = !registration.getContext().beans().withBeanType(CONFIGURATION).isEmpty();
        Set<String> names = listenedTypes(listeners.getListeners(), observed.getTypes(), applicationConfiguration,
                externalized);
        services.forService(ListenedEventTypes.class)
                .atPhase(Phase.STATIC_INIT)
                .onStart(context -> new ListenedEventTypes(names));
        syntheticBeans.produce(SyntheticBeanBuildItem.configure(ListenedEventTypes.class)
                .scope(Singleton.class)
                .serviceValue(ListenedEventTypes.class)
                .done());
    }

    /**
     * @param observed the event types externalization observes
     * @param applicationConfiguration whether the application declares its own {@code EventExternalizationConfiguration}
     */
    static Set<String> listenedTypes(List<ListenerData> listeners, Set<DotName> observed,
            boolean applicationConfiguration, List<ExternalizedTypeBuildItem> externalized) {
        Set<DotName> selectable = applicationConfiguration ? observed : Set.of();
        return Stream.of(listeners.stream().map(ListenerData::eventType), selectable.stream().map(DotName::toString),
                externalized.stream().map(ExternalizedTypeBuildItem::getTypeName))
                .flatMap(Function.identity())
                .collect(Collectors.toUnmodifiableSet());
    }
}
