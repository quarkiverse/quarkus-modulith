package io.quarkiverse.modulith.deployment;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jboss.jandex.AnnotationInstance;
import org.jboss.jandex.ClassInfo;
import org.jboss.jandex.DotName;
import org.jboss.jandex.IndexView;
import org.springframework.modulith.ApplicationModuleInitializer;

import io.quarkiverse.modulith.core.ApplicationModule;
import io.quarkiverse.modulith.core.ApplicationModules;
import io.quarkiverse.modulith.deployment.model.InitializerOrderBuildItem;
import io.quarkiverse.modulith.runtime.initializer.ModuleInitializerInvoker;
import io.quarkiverse.modulith.runtime.model.ApplicationModulesRuntimeProducer;
import io.quarkus.arc.deployment.AdditionalBeanBuildItem;
import io.quarkus.arc.deployment.UnremovableBeanBuildItem;
import io.quarkus.deployment.annotations.BuildProducer;
import io.quarkus.deployment.annotations.BuildStep;
import io.quarkus.deployment.builditem.AdditionalIndexedClassesBuildItem;
import io.quarkus.deployment.builditem.CombinedIndexBuildItem;

/**
 * Support for {@link ApplicationModuleInitializer} beans, Spring Modulith's and the deprecated Quarkus Modulith
 * interface that extends it: they run at startup in the dependency order of their modules, computed here at build
 * time.
 */
class InitializerProcessor {

    /**
     * Spring Modulith's interface, then Quarkus Modulith's deprecated one, named by string to avoid its deprecation.
     */
    static final List<DotName> INITIALIZERS = List.of(DotName.createSimple(ApplicationModuleInitializer.class),
            DotName.createSimple("io.quarkiverse.modulith.ApplicationModuleInitializer"));
    static final DotName PRIORITY = DotName.createSimple("jakarta.annotation.Priority");

    /**
     * Initializers are looked up programmatically by the invoker, so nothing injects them.
     */
    @BuildStep
    UnremovableBeanBuildItem keepInitializers() {
        return UnremovableBeanBuildItem.beanTypes(Set.copyOf(INITIALIZERS));
    }

    /**
     * Indexes both interfaces, which live in a library without an index, so ArC sees that an implementation of
     * Quarkus Modulith's interface has Spring Modulith's as a bean type, and the implementations of both are found.
     */
    @BuildStep
    AdditionalIndexedClassesBuildItem indexInitializerTypes() {
        return new AdditionalIndexedClassesBuildItem(INITIALIZERS.stream().map(DotName::toString).toArray(String[]::new));
    }

    /**
     * The invoker observes the startup event, which keeps it. The producer is unremovable because applications and
     * tests look its {@code ApplicationModules} and {@code ApplicationModulesRuntime} beans up programmatically too.
     */
    @BuildStep
    void runtimeBeans(BuildProducer<AdditionalBeanBuildItem> beans) {
        beans.produce(AdditionalBeanBuildItem.builder().addBeanClasses(ModuleInitializerInvoker.class).build());
        beans.produce(AdditionalBeanBuildItem.builder().addBeanClasses(ApplicationModulesRuntimeProducer.class)
                .setUnremovable().build());
    }

    @BuildStep
    InitializerOrderBuildItem initializerOrder(CombinedIndexBuildItem index, ModuleModelBuildItem model) {
        return new InitializerOrderBuildItem(order(index.getIndex(), model.getApplicationModules()));
    }

    /**
     * @return the concrete initializer classes, ordered by the dependency order of their modules, then by
     *         {@code @Priority}, then by name. Initializers outside any module come last.
     */
    static List<String> order(IndexView index, Optional<ApplicationModules> modules) {
        List<String> order = modules.map(it -> it.stream().map(ApplicationModule::getName).toList()).orElse(List.of());
        return INITIALIZERS.stream().flatMap(it -> index.getAllKnownImplementations(it).stream())
                .collect(Collectors.toMap(ClassInfo::name, Function.identity(), (first, second) -> first))
                .values().stream()
                .filter(it -> !it.isAbstract())
                .sorted(Comparator.<ClassInfo> comparingInt(it -> moduleIndex(it, modules, order))
                        .thenComparingInt(InitializerProcessor::priority)
                        .thenComparing(it -> it.name().toString()))
                .map(it -> it.name().toString())
                .toList();
    }

    private static int moduleIndex(ClassInfo type, Optional<ApplicationModules> modules, List<String> order) {
        return modules.flatMap(it -> it.getModuleForType(type.name().toString()))
                .map(it -> order.indexOf(it.getName()))
                .orElse(order.size());
    }

    private static int priority(ClassInfo type) {
        return Optional.ofNullable(type.declaredAnnotation(PRIORITY)).map(AnnotationInstance::value)
                .map(it -> it.asInt()).orElse(0);
    }
}
