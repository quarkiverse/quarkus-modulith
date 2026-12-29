package io.quarkiverse.modulith.events.deployment.externalization;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

import jakarta.enterprise.inject.Default;
import jakarta.enterprise.inject.Produces;
import jakarta.enterprise.inject.spi.EventContext;
import jakarta.inject.Singleton;

import org.jboss.jandex.AnnotationInstance;
import org.jboss.jandex.AnnotationTarget;
import org.jboss.jandex.ClassInfo;
import org.jboss.jandex.ClassType;
import org.jboss.jandex.DotName;
import org.jboss.jandex.IndexView;
import org.jboss.logging.Logger;

import io.quarkiverse.modulith.deployment.ModuleModelBuildItem;
import io.quarkiverse.modulith.events.EventExternalizationConfiguration;
import io.quarkiverse.modulith.events.ExternalizationMode;
import io.quarkiverse.modulith.events.ParsedRoutingTarget;
import io.quarkiverse.modulith.events.RoutingTarget;
import io.quarkiverse.modulith.events.core.EventPublicationRepository;
import io.quarkiverse.modulith.events.externalization.EventExternalizationTransport;
import io.quarkiverse.modulith.events.externalization.EventExternalizer;
import io.quarkiverse.modulith.events.externalization.ExternalizationStrategy;
import io.quarkiverse.modulith.events.externalization.impl.CompiledRoutingExpressions;
import io.quarkiverse.modulith.events.externalization.impl.DefaultConfigurationCreator;
import io.quarkiverse.modulith.events.externalization.impl.ExternalizationObservers;
import io.quarkiverse.modulith.events.externalization.impl.ExternalizationRedeliveryCreator;
import io.quarkiverse.modulith.events.externalization.impl.FanOutTransportCreator;
import io.quarkiverse.modulith.events.externalization.impl.RoutingExpression;
import io.quarkiverse.modulith.events.externalization.runtime.EventExternalizerModuleListener;
import io.quarkiverse.modulith.events.externalization.runtime.ExternalizationPublications;
import io.quarkiverse.modulith.events.externalization.runtime.ExternalizationRedeliveryDecorator;
import io.quarkiverse.modulith.events.externalization.runtime.ExternalizationRuntimeConfig;
import io.quarkiverse.modulith.events.externalization.runtime.FanOutTransport;
import io.quarkiverse.modulith.events.externalization.runtime.JtaExternalizationTransactions;
import io.quarkiverse.modulith.events.externalization.runtime.NoExternalizationTransactions;
import io.quarkiverse.modulith.events.externalization.runtime.OutboxDrain;
import io.quarkiverse.modulith.events.externalization.runtime.OutboxEventExternalizer;
import io.quarkiverse.modulith.events.externalization.runtime.OutboxResubmissionExclusion;
import io.quarkiverse.modulith.events.externalization.runtime.RoutingResolver;
import io.quarkiverse.modulith.events.spi.EventRedelivery;
import io.quarkiverse.modulith.runtime.events.ListenerBuildTimeConfig;
import io.quarkiverse.modulith.runtime.events.ListenerExecutorKind;
import io.quarkiverse.modulith.runtime.events.VirtualThreadListenerExecutor;
import io.quarkiverse.modulith.runtime.events.WorkerListenerExecutor;
import io.quarkus.arc.deployment.AdditionalBeanBuildItem;
import io.quarkus.arc.deployment.BeanRegistrationPhaseBuildItem;
import io.quarkus.arc.deployment.BeanRegistrationPhaseBuildItem.BeanConfiguratorBuildItem;
import io.quarkus.arc.deployment.GeneratedBeanBuildItem;
import io.quarkus.arc.deployment.GeneratedBeanGizmoAdaptor;
import io.quarkus.arc.deployment.ObserverRegistrationPhaseBuildItem;
import io.quarkus.arc.deployment.ObserverRegistrationPhaseBuildItem.ObserverConfiguratorBuildItem;
import io.quarkus.arc.deployment.UnremovableBeanBuildItem;
import io.quarkus.arc.deployment.ValidationPhaseBuildItem;
import io.quarkus.arc.deployment.ValidationPhaseBuildItem.ValidationErrorBuildItem;
import io.quarkus.arc.processor.BeanInfo;
import io.quarkus.deployment.Capabilities;
import io.quarkus.deployment.Capability;
import io.quarkus.deployment.GeneratedClassGizmoAdaptor;
import io.quarkus.deployment.annotations.BuildProducer;
import io.quarkus.deployment.annotations.BuildStep;
import io.quarkus.deployment.builditem.CombinedIndexBuildItem;
import io.quarkus.deployment.builditem.GeneratedClassBuildItem;
import io.quarkus.deployment.builditem.nativeimage.ReflectiveClassBuildItem;
import io.quarkus.deployment.builditem.nativeimage.ReflectiveHierarchyBuildItem;
import io.quarkus.gizmo.ClassCreator;
import io.quarkus.gizmo.MethodCreator;
import io.quarkus.gizmo.MethodDescriptor;
import io.quarkus.gizmo2.Expr;
import io.quarkus.gizmo2.creator.BlockCreator;
import io.quarkus.gizmo2.desc.MethodDesc;

/**
 * Build steps of event externalization: finds the externalized types, compiles their routing expressions, registers
 * the beans of the configured mode and the observers of the event types the application fires.
 */
class ExternalizationProcessor {

    static final String GENERATED_EXPRESSIONS = "io.quarkiverse.modulith.events.externalization.impl."
            + "GeneratedRoutingExpressions";
    private static final Logger LOG = Logger.getLogger(ExternalizationProcessor.class);
    private static final DotName TRANSPORT = DotName.createSimple(EventExternalizationTransport.class);
    private static final DotName PRODUCES = DotName.createSimple(Produces.class);
    private static final DotName CONFIGURATION = DotName.createSimple(EventExternalizationConfiguration.class);
    private static final DotName REDELIVERY = DotName.createSimple(EventRedelivery.class);
    private static final DotName REPOSITORY = DotName.createSimple(EventPublicationRepository.class);
    /**
     * Observers are restricted to events without qualifiers, so that container lifecycle events such as
     * {@code @Initialized(ApplicationScoped.class)} never reach externalization.
     */
    private static final DotName DEFAULT = DotName.createSimple(Default.class);
    private static final String REASON = "Quarkus Modulith event externalization";
    private static final String ROUTING_ANNOTATIONS = "quarkus.modulith.events.externalization.routing-annotations";

    /**
     * A routing expression class is an application class exactly when its event type is, so that it shares the
     * event's class loader in dev and test mode.
     */
    private static final Function<String, String> GENERATED_TO_EVENT_TYPE = RoutingExpressionCompiler::eventTypeOf;

    @BuildStep
    ExternalizationBuildItem externalization(ExternalizationBuildTimeConfig config, CombinedIndexBuildItem index,
            List<ExternalizationTransportBuildItem> transports) {
        boolean transport = !transports.isEmpty() || hasApplicationTransport(index.getIndex());
        LOG.debugf("Externalization transports of extensions: %s",
                transports.stream().map(ExternalizationTransportBuildItem::getName).toList());
        return new ExternalizationBuildItem(config.enabled() && transport, config.mode());
    }

    /**
     * @return whether the application declares a transport bean of its own, as a class or a producer
     */
    static boolean hasApplicationTransport(IndexView index) {
        if (!index.getAllKnownImplementations(TRANSPORT).isEmpty()) {
            return true;
        }
        for (AnnotationInstance produces : index.getAnnotations(PRODUCES)) {
            AnnotationTarget target = produces.target();
            boolean method = target.kind() == AnnotationTarget.Kind.METHOD
                    && target.asMethod().returnType().name().equals(TRANSPORT);
            boolean field = target.kind() == AnnotationTarget.Kind.FIELD
                    && target.asField().type().name().equals(TRANSPORT);
            if (method || field) {
                return true;
            }
        }
        return false;
    }

    @BuildStep
    void beans(ExternalizationBuildItem externalization, Optional<ExternalizationStrategyBuildItem> outbox,
            Capabilities capabilities, ListenerBuildTimeConfig listeners, BuildProducer<AdditionalBeanBuildItem> beans) {
        if (!externalization.isActive()) {
            return;
        }
        beans.produce(AdditionalBeanBuildItem.builder()
                .addBeanClasses(RoutingResolver.class, ExternalizationPublications.class,
                        capabilities.isPresent(Capability.TRANSACTIONS) ? JtaExternalizationTransactions.class
                                : NoExternalizationTransactions.class,
                        // the executor module listeners run on, also when the application has no module listener
                        listeners.executor() == ListenerExecutorKind.VIRTUAL_THREADS
                                ? VirtualThreadListenerExecutor.class
                                : WorkerListenerExecutor.class)
                .build());
        // looked up programmatically by the generated observers and by outbox jobs
        AdditionalBeanBuildItem.Builder unremovable = AdditionalBeanBuildItem.builder().setUnremovable()
                .addBeanClasses(EventExternalizer.class);
        if (externalization.getMode() == ExternalizationMode.MODULE_LISTENER) {
            unremovable.addBeanClasses(EventExternalizerModuleListener.class, ExternalizationRedeliveryDecorator.class);
        } else if (outbox.isEmpty()) {
            // the exclusion is looked up programmatically by the event publication registry
            unremovable.addBeanClasses(OutboxEventExternalizer.class, OutboxDrain.class,
                    ExternalizationRedeliveryDecorator.class, OutboxResubmissionExclusion.class);
        } else {
            LOG.debugf("The outbox of %s externalizes events", outbox.get().getName());
        }
        beans.produce(unremovable.build());
    }

    @BuildStep
    ExternalizationExpressionsBuildItem externalizedTypes(ExternalizationBuildItem externalization,
            ExternalizationBuildTimeConfig config, CombinedIndexBuildItem index, ModuleModelBuildItem model,
            BuildProducer<ExternalizedTypeBuildItem> types,
            BuildProducer<GeneratedClassBuildItem> generatedClasses,
            BuildProducer<GeneratedBeanBuildItem> generatedBeans,
            BuildProducer<UnremovableBeanBuildItem> unremovable,
            BuildProducer<ReflectiveHierarchyBuildItem> hierarchy,
            BuildProducer<ReflectiveClassBuildItem> reflection) {
        if (!externalization.isActive()) {
            return new ExternalizationExpressionsBuildItem(Set.of(), Set.of());
        }
        ExternalizedTypeScanner scanner = new ExternalizedTypeScanner(index.getIndex(), index.getComputingIndex(),
                routingAnnotations(config.routingAnnotations().orElse(List.of()), index.getComputingIndex()));
        Map<DotName, List<AnnotationInstance>> externalized = scanner.scan();
        Map<DotName, List<AnnotationInstance>> routed = scanner.scanRoutingAnnotations();
        Optional<String> basePackage = Optional.ofNullable(model.getModel()).map(found -> found.basePackage());
        RoutingExpressionCompiler compiler = new RoutingExpressionCompiler(index.getComputingIndex(),
                NamedBeans.scan(index.getIndex()),
                new GeneratedClassGizmoAdaptor(generatedClasses, GENERATED_TO_EVENT_TYPE),
                GeneratedClassGizmoAdaptor::isApplicationClass);
        ExpressionCompilation compilation = new ExpressionCompilation(compiler, index.getComputingIndex());
        externalized.forEach((type, annotations) -> {
            String declaration = ExternalizedTypeScanner.declaration(annotations);
            types.produce(new ExternalizedTypeBuildItem(type.toString(), declaration,
                    staticTarget(type.toString(), declaration, basePackage)));
            compilation.compile(type, "@Externalized", ExternalizedTypeScanner.declarations(annotations));
        });
        routed.forEach((type, annotations) -> compilation.compile(type, "The routing annotation",
                scanner.routingDeclarations(annotations)));
        if (!compilation.problems().isEmpty()) {
            throw new IllegalStateException("Invalid routing expressions:\n" + String.join("\n", compilation.problems()));
        }
        Set<DotName> typeNames = new TreeSet<>(externalized.keySet());
        typeNames.addAll(routed.keySet());
        typeNames.forEach(type -> hierarchy.produce(ReflectiveHierarchyBuildItem.builder(type).source(REASON).build()));
        generateExpressionTable(compilation.compiled(), generatedBeans);
        Set<String> calledBeans = new HashSet<>(compilation.beanNames());
        unremovable.produce(new UnremovableBeanBuildItem(bean -> calledBeans.contains(bean.getName())));
        reflection.produce(ReflectiveClassBuildItem.builder(scanner.annotationTypes().stream()
                .map(DotName::toString).toArray(String[]::new)).methods().reason(REASON).build());
        return new ExternalizationExpressionsBuildItem(compilation.beanNames(),
                typeNames.stream().map(DotName::toString).collect(Collectors.toSet()));
    }

    /**
     * @return the configured routing annotations
     * @throws IllegalStateException if one of them is not an annotation type on the class path
     */
    static Set<DotName> routingAnnotations(List<String> configured, IndexView index) {
        Set<DotName> annotations = new TreeSet<>();
        for (String name : configured) {
            DotName annotation = DotName.createSimple(name.trim());
            if (!Optional.ofNullable(index.getClassByName(annotation)).filter(ClassInfo::isAnnotation).isPresent()) {
                throw new IllegalStateException(ROUTING_ANNOTATIONS + " names " + name.trim()
                        + ", which is not an annotation type on the class path");
            }
            annotations.add(annotation);
        }
        return annotations;
    }

    /**
     * @return the target the default configuration routes the type to, empty when the declared target is an
     *         expression
     */
    static Optional<String> staticTarget(String typeName, String declaration, Optional<String> basePackage) {
        Optional<String> declared = ParsedRoutingTarget.parse(declaration).getTarget();
        if (declared.isPresent()) {
            return declared.filter(target -> !RoutingTarget.isExpression(target));
        }
        int lastDot = typeName.lastIndexOf('.');
        String packageName = lastDot < 0 ? "" : typeName.substring(0, lastDot);
        return Optional.of(basePackage
                .filter(candidate -> packageName.equals(candidate) || packageName.startsWith(candidate + "."))
                .map(candidate -> typeName.substring(candidate.length() + 1))
                .orElse(typeName));
    }

    /**
     * @return the target and key parts of the declarations that are expressions
     */
    static Set<String> expressions(Set<String> declarations) {
        Set<String> result = new TreeSet<>();
        for (String declaration : declarations) {
            ParsedRoutingTarget parsed = ParsedRoutingTarget.parse(declaration);
            parsed.getTarget().filter(RoutingTarget::isExpression).ifPresent(result::add);
            parsed.getKey().filter(RoutingTarget::isExpression).ifPresent(result::add);
        }
        return result;
    }

    static Set<String> beanNames(ExpressionTemplate template) {
        Set<String> names = new TreeSet<>();
        for (TemplateSegment segment : template.segments()) {
            if (segment instanceof ExpressionSegment part) {
                collectBeanNames(part.expression(), names);
            }
        }
        return names;
    }

    private static void collectBeanNames(ExpressionNode expression, Set<String> names) {
        if (expression instanceof Concatenation concatenation) {
            concatenation.operands().forEach(operand -> collectBeanNames(operand, names));
        } else if (expression instanceof ExpressionChain chain) {
            if (!chain.startsAtEvent()) {
                names.add(chain.beanName());
            }
            for (ExpressionMember member : chain.members()) {
                member.arguments().forEach(argument -> collectBeanNames(argument, names));
            }
        }
    }

    private static void generateExpressionTable(List<CompiledExpression> compiled,
            BuildProducer<GeneratedBeanBuildItem> generatedBeans) {
        try (ClassCreator table = ClassCreator.builder().classOutput(new GeneratedBeanGizmoAdaptor(generatedBeans))
                .className(GENERATED_EXPRESSIONS).superClass(CompiledRoutingExpressions.class).build()) {
            table.addAnnotation(Singleton.class);
            MethodCreator constructor = table.getMethodCreator(MethodDescriptor.ofConstructor(GENERATED_EXPRESSIONS));
            constructor.invokeSpecialMethod(MethodDescriptor.ofConstructor(CompiledRoutingExpressions.class),
                    constructor.getThis());
            MethodDescriptor register = MethodDescriptor.ofMethod(CompiledRoutingExpressions.class, "register",
                    void.class, String.class, String.class, RoutingExpression.class);
            for (CompiledExpression entry : compiled) {
                constructor.invokeVirtualMethod(register, constructor.getThis(), constructor.load(entry.type()),
                        constructor.load(entry.expression()),
                        constructor.newInstance(MethodDescriptor.ofConstructor(entry.className())));
            }
            constructor.returnVoid();
        }
    }

    @BuildStep
    void syntheticBeans(ExternalizationBuildItem externalization, Optional<ExternalizationStrategyBuildItem> outbox,
            BeanRegistrationPhaseBuildItem registration, ModuleModelBuildItem model,
            BuildProducer<BeanConfiguratorBuildItem> configurators) {
        if (!externalization.isActive()) {
            return;
        }
        if (registration.getContext().beans().withBeanType(CONFIGURATION).isEmpty()) {
            String[] packages = Optional.ofNullable(model.getModel()).map(found -> new String[] { found.basePackage() })
                    .orElse(new String[0]);
            configurators.produce(new BeanConfiguratorBuildItem(registration.getContext()
                    .configure(EventExternalizationConfiguration.class)
                    .types(EventExternalizationConfiguration.class)
                    .scope(Singleton.class)
                    .param(DefaultConfigurationCreator.PACKAGES, packages)
                    .addInjectionPoint(ClassType.create(ExternalizationRuntimeConfig.class))
                    .creator(DefaultConfigurationCreator.class)));
        }
        Optional.of(registration.getContext())
                .filter(context -> storesPublications(externalization.getMode(), outbox))
                .filter(context -> context.beans().withBeanType(REDELIVERY).isEmpty())
                .ifPresent(context -> configurators.produce(new BeanConfiguratorBuildItem(registration.getContext()
                        .configure(EventRedelivery.class)
                        .types(EventRedelivery.class)
                        .scope(Singleton.class)
                        .addInjectionPoint(ClassType.create(ExternalizationStrategy.class))
                        .creator(ExternalizationRedeliveryCreator.class))));
    }

    /**
     * Finds the transports events are sent through. With several, registers the {@link FanOutTransport} as the bean
     * the externalizer injects, an alternative so that it wins against the beans it sends through, which are kept
     * although nothing injects them anymore. It has the highest priority there is, so that no alternative of the
     * application, which the transports were chosen among, ties with it.
     */
    @BuildStep
    ExternalizationTransportBeansBuildItem transportBeans(ExternalizationBuildItem externalization,
            BeanRegistrationPhaseBuildItem registration, BuildProducer<BeanConfiguratorBuildItem> configurators,
            BuildProducer<UnremovableBeanBuildItem> unremovable) {
        if (!externalization.isActive()) {
            return new ExternalizationTransportBeansBuildItem(List.of());
        }
        List<BeanInfo> transports = TransportBeans
                .resolve(registration.getBeanProcessor().getBeanDeployment().getBeanResolver());
        List<String> beanClasses = transports.stream().map(bean -> bean.getBeanClass().toString()).toList();
        if (transports.size() > 1) {
            LOG.debugf("Events are externalized through %d transports: %s", transports.size(), beanClasses);
            Set<String> identifiers = transports.stream().map(BeanInfo::getIdentifier).collect(Collectors.toSet());
            unremovable.produce(new UnremovableBeanBuildItem(bean -> identifiers.contains(bean.getIdentifier())));
            configurators.produce(new BeanConfiguratorBuildItem(registration.getContext()
                    .configure(FanOutTransport.class)
                    .types(EventExternalizationTransport.class)
                    .scope(Singleton.class)
                    .alternative(true)
                    .priority(Integer.MAX_VALUE)
                    .param(FanOutTransportCreator.TRANSPORTS,
                            transports.stream().map(BeanInfo::getIdentifier).toArray(String[]::new))
                    .creator(FanOutTransportCreator.class)));
        }
        return new ExternalizationTransportBeansBuildItem(beanClasses);
    }

    /**
     * @return whether the strategy of the mode stores event publications, which the registry resubmits through
     *         {@link EventRedelivery}
     */
    static boolean storesPublications(ExternalizationMode mode, Optional<ExternalizationStrategyBuildItem> outbox) {
        return mode == ExternalizationMode.MODULE_LISTENER || outbox.isEmpty();
    }

    /**
     * @return whether the mode needs an {@link EventPublicationRepository}: the outbox on the registry
     */
    static boolean needsRepository(ExternalizationMode mode, Optional<ExternalizationStrategyBuildItem> outbox) {
        return mode == ExternalizationMode.OUTBOX && outbox.isEmpty();
    }

    @BuildStep
    ObservedEventTypesBuildItem observedTypes(ExternalizationBuildItem externalization,
            BeanRegistrationPhaseBuildItem registration, ExternalizationExpressionsBuildItem expressions,
            CombinedIndexBuildItem index) {
        if (!externalization.isActive()) {
            return new ObservedEventTypesBuildItem(Set.of());
        }
        return new ObservedEventTypesBuildItem(new ObservedEventTypes(index.getComputingIndex(),
                GeneratedClassGizmoAdaptor::isApplicationClass)
                .collect(registration.getInjectionPoints().stream()
                        .map(point -> new EventInjectionPoint(point.getRequiredType(),
                                point.getTargetBean().map(bean -> bean.getBeanClass().toString()).orElse("")))
                        .toList(), expressions.getExternalizedTypes()));
    }

    @BuildStep
    ExternalizableEventTypesBuildItem externalizableTypes(ObservedEventTypesBuildItem observed,
            ExternalizationExpressionsBuildItem expressions, BeanRegistrationPhaseBuildItem registration) {
        return new ExternalizableEventTypesBuildItem(externalizableTypes(observed.getTypes(),
                expressions.getExternalizedTypes(),
                registration.getContext().beans().withBeanType(CONFIGURATION).isEmpty()));
    }

    /**
     * @return the types the default configuration selects, which are the ones carrying a supported annotation. With a
     *         configuration of the application any observed event may be externalized, so the observed types.
     */
    static Set<String> externalizableTypes(Set<DotName> observed, Set<String> externalized,
            boolean defaultConfiguration) {
        return defaultConfiguration ? externalized
                : observed.stream().map(DotName::toString).collect(Collectors.toSet());
    }

    @BuildStep
    void observers(ObservedEventTypesBuildItem types, ObserverRegistrationPhaseBuildItem registration,
            BuildProducer<ObserverConfiguratorBuildItem> observers) {
        for (DotName type : types.getTypes()) {
            observers.produce(new ObserverConfiguratorBuildItem(registration.getContext().configure()
                    .beanClass(DotName.createSimple(ExternalizationObservers.class))
                    .observedType(ClassType.create(type))
                    .addQualifier(DEFAULT)
                    .notify(generation -> {
                        BlockCreator block = generation.notifyMethod();
                        Expr event = block.invokeInterface(MethodDesc.of(EventContext.class, "getEvent", Object.class),
                                generation.eventContext());
                        block.invokeStatic(MethodDesc.of(ExternalizationObservers.class, "notify", void.class,
                                Object.class), event);
                        block.return_();
                    })));
        }
    }

    @BuildStep
    void validate(ExternalizationBuildItem externalization, Optional<ExternalizationStrategyBuildItem> outbox,
            ExternalizationExpressionsBuildItem expressions, ValidationPhaseBuildItem validation,
            BuildProducer<ValidationErrorBuildItem> errors) {
        if (!externalization.isActive()) {
            return;
        }
        List<Throwable> problems = new ArrayList<>();
        Optional.of(validation.getContext())
                .filter(context -> needsRepository(externalization.getMode(), outbox))
                .filter(context -> context.beans().withBeanType(REPOSITORY).isEmpty())
                .ifPresent(context -> problems
                        .add(new IllegalStateException("The outbox externalization mode records events as event"
                                + " publications and needs an EventPublicationRepository bean: add an event publication store such"
                                + " as quarkus-modulith-events-jpa, or quarkus-modulith-events-jobrunr to use JobRunr as the"
                                + " outbox, or set " + ExternalizationMode.PROPERTY + "=module-listener")));
        for (String name : expressions.getBeanNames()) {
            if (validation.getContext().beans().withName(name).isEmpty()) {
                problems.add(new IllegalStateException("The routing expressions of @Externalized call the bean "
                        + name + ", which is not a CDI bean: give the class annotated with @Named(\"" + name
                        + "\") a scope such as @ApplicationScoped"));
            }
        }
        if (!problems.isEmpty()) {
            errors.produce(new ValidationErrorBuildItem(problems));
        }
    }
}
