package io.quarkiverse.modulith.core;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

/**
 * The module model of the running application together with the {@link ApplicationRuntime}, like Spring Modulith's
 * {@code ApplicationModulesRuntime}. Quarkus Modulith provides it as a bean.
 */
public final class ApplicationModulesRuntime implements Supplier<ApplicationModules> {

    private final ReentrantLock lock = new ReentrantLock();
    private final Supplier<ApplicationModules> source;
    private final ApplicationRuntime runtime;
    private ApplicationModules modules;

    /**
     * Creates a new {@link ApplicationModulesRuntime} for the given {@link ApplicationModules} and
     * {@link ApplicationRuntime}.
     *
     * @param modules must not be {@literal null}
     * @param runtime must not be {@literal null}
     */
    public ApplicationModulesRuntime(ApplicationModules modules, ApplicationRuntime runtime) {
        this(supplierOf(modules), runtime);
    }

    /**
     * Creates a new {@link ApplicationModulesRuntime} that obtains the {@link ApplicationModules} from the given
     * supplier when they are first needed, and only once, like Spring Modulith's constructor.
     *
     * @param modules must not be {@literal null} and must not return {@literal null}
     * @param runtime must not be {@literal null}
     */
    public ApplicationModulesRuntime(Supplier<ApplicationModules> modules, ApplicationRuntime runtime) {
        this.source = Objects.requireNonNull(modules, "ApplicationModules must not be null!");
        this.runtime = Objects.requireNonNull(runtime, "ApplicationRuntime must not be null!");
    }

    private static Supplier<ApplicationModules> supplierOf(ApplicationModules modules) {
        Objects.requireNonNull(modules, "ApplicationModules must not be null!");
        return () -> modules;
    }

    /**
     * @throws IllegalStateException if the supplier this instance was created with returns {@literal null}
     */
    @Override
    public ApplicationModules get() {
        lock.lock();
        try {
            if (Objects.isNull(modules)) {
                modules = Optional.ofNullable(source.get()).orElseThrow(
                        () -> new IllegalStateException("The supplier of the ApplicationModules returned null"));
            }
            return modules;
        } finally {
            lock.unlock();
        }
    }

    /**
     * @return whether the type belongs to the application or to one of its modules
     */
    public boolean isApplicationClass(Class<?> type) {
        return runtime.isApplicationClass(type) || get().contains(type);
    }

    /**
     * @return the type the bean was declared with
     */
    public Class<?> getUserClass(Object bean, String beanName) {
        return runtime.getUserClass(bean, beanName);
    }

    public ApplicationRuntime getRuntime() {
        return runtime;
    }
}
