package io.quarkiverse.modulith;

/**
 * A bean that initializes its application module at startup. Initializers run in the dependency order of their
 * modules, so an initializer can rely on the modules its module depends on being initialized, like Spring Modulith's
 * {@code ApplicationModuleInitializer}.
 * <p>
 * Implementations are CDI beans in a module package. Beans implementing this interface are kept even if nothing
 * injects them, and run at startup. Within a module, {@code @Priority} (lower first) and then the class name decide.
 * <p>
 * It extends Spring Modulith's interface, which is on the class path through this artifact, so an implementation of
 * either interface runs once.
 *
 * @deprecated Implement {@link org.springframework.modulith.ApplicationModuleInitializer}, which Quarkus Modulith runs
 *             the same way. Planned for removal in 3.0.0.
 */
@Deprecated(since = "2.1.0", forRemoval = true)
@FunctionalInterface
public interface ApplicationModuleInitializer extends org.springframework.modulith.ApplicationModuleInitializer {

    /**
     * Initializes the module. Exceptions abort the startup.
     */
    @Override
    void initialize();
}
