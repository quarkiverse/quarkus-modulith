package io.quarkiverse.modulith.deployment;

import java.util.List;

import jakarta.inject.Singleton;

import io.quarkiverse.modulith.core.ApplicationModuleIdentifiers;
import io.quarkiverse.modulith.core.ApplicationModules;
import io.quarkiverse.modulith.core.ApplicationRuntime;
import io.quarkiverse.modulith.core.ModelData;
import io.quarkiverse.modulith.deployment.model.InitializerOrderBuildItem;
import io.quarkiverse.modulith.runtime.initializer.InitializerOrder;
import io.quarkiverse.modulith.runtime.model.QuarkusApplicationRuntime;
import io.quarkiverse.modulith.runtime.model.RecordedModuleIdentifiers;
import io.quarkus.arc.deployment.SyntheticBeanBuildItem;
import io.quarkus.core.Phase;
import io.quarkus.core.deployment.service.ServiceRegistrar;
import io.quarkus.deployment.annotations.BuildProducer;
import io.quarkus.deployment.annotations.BuildStep;
import io.quarkus.deployment.builditem.ApplicationInfoBuildItem;

/**
 * Publishes the application runtime, the module identifiers and the initializer order as static-init services backing
 * their beans. The module model itself is a resource the runtime reads on first use.
 */
class ModelRecordingSteps {

    @BuildStep
    void applicationModulesBean(ServiceRegistrar services, ModuleModelBuildItem model, ApplicationInfoBuildItem application,
            InitializerOrderBuildItem initializers, BuildProducer<SyntheticBeanBuildItem> syntheticBeans) {
        ModelData data = model.getModelData();
        String id = application.getName();
        String mainClass = ModelProcessor.mainClass(model).orElse("");
        List<String> rootPackages = List.copyOf(data.rootPackages());
        services.forService(ApplicationRuntime.class)
                .atPhase(Phase.STATIC_INIT)
                .onStart(context -> new QuarkusApplicationRuntime(id, mainClass, rootPackages));
        syntheticBeans.produce(SyntheticBeanBuildItem.configure(ApplicationRuntime.class)
                .scope(Singleton.class)
                .unremovable()
                .serviceValue(ApplicationRuntime.class)
                .done());

        // Recorded, so that injecting the identifiers does not read the module model. A default bean, since the type
        // is public and an application may produce its own.
        List<String> identifiers = model.getApplicationModules().map(ModelRecordingSteps::identifiers).orElse(List.of());
        services.forService(ApplicationModuleIdentifiers.class)
                .atPhase(Phase.STATIC_INIT)
                .onStart(context -> RecordedModuleIdentifiers.of(identifiers));
        syntheticBeans.produce(SyntheticBeanBuildItem.configure(ApplicationModuleIdentifiers.class)
                .scope(Singleton.class)
                .defaultBean()
                .serviceValue(ApplicationModuleIdentifiers.class)
                .done());

        List<String> order = initializers.getClassNames();
        services.forService(InitializerOrder.class)
                .atPhase(Phase.STATIC_INIT)
                .onStart(context -> new InitializerOrder(order));
        syntheticBeans.produce(SyntheticBeanBuildItem.configure(InitializerOrder.class)
                .scope(Singleton.class)
                .serviceValue(InitializerOrder.class)
                .done());
    }

    /**
     * @return the module identifiers in dependency order, a module after the modules it depends on, like Spring
     *         Modulith's {@code ApplicationModuleIdentifiers} bean
     */
    static List<String> identifiers(ApplicationModules modules) {
        return modules.stream().map(it -> it.getIdentifier().toString()).toList();
    }
}
