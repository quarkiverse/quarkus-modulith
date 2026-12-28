package io.quarkiverse.modulith.runtime.initializer;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import jakarta.enterprise.context.Dependent;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.inject.Any;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import org.jboss.logging.Logger;
import org.springframework.modulith.ApplicationModuleInitializer;

import io.quarkus.runtime.StartupEvent;

/**
 * Runs the {@link ApplicationModuleInitializer} beans at startup, in module dependency order. Beans implementing the
 * deprecated {@code io.quarkiverse.modulith.ApplicationModuleInitializer} are among them, since it extends Spring
 * Modulith's interface, and are also looked up by the deprecated interface, which keeps a bean whose
 * {@code @Typed} names only that one.
 */
@Singleton
public class ModuleInitializerInvoker {

    private static final Logger LOG = Logger.getLogger(ModuleInitializerInvoker.class);

    @Inject
    @Any
    Instance<ApplicationModuleInitializer> initializers;

    @Inject
    @Any
    @SuppressWarnings("deprecation")
    Instance<io.quarkiverse.modulith.ApplicationModuleInitializer> deprecatedInitializers;

    @Inject
    InitializerOrder order;

    void onStart(@Observes StartupEvent event) {
        Stream.<Instance.Handle<? extends ApplicationModuleInitializer>> concat(initializers.handlesStream(),
                deprecatedInitializers.handlesStream())
                .collect(Collectors.toMap(Instance.Handle::getBean, Function.identity(), (first, second) -> first,
                        LinkedHashMap::new))
                .values().stream()
                .sorted(Comparator.comparingInt(it -> order.indexOf(it.getBean().getBeanClass())))
                .forEach(ModuleInitializerInvoker::invoke);
    }

    /**
     * Runs the initializer of the handle, then destroys a {@code @Dependent} instance, which nothing else holds, also
     * when the initializer fails.
     */
    static void invoke(Instance.Handle<? extends ApplicationModuleInitializer> handle) {
        String name = handle.getBean().getBeanClass().getName();
        try {
            LOG.debugf("Initializing %s.", name);
            handle.get().initialize();
            LOG.debugf("Initializing %s done.", name);
        } finally {
            if (handle.getBean().getScope() == Dependent.class) {
                handle.destroy();
            }
        }
    }
}
