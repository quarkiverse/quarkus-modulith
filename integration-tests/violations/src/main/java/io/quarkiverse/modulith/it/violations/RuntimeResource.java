package io.quarkiverse.modulith.it.violations;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import org.springframework.modulith.Modulith;

import io.quarkiverse.modulith.core.ApplicationModule;
import io.quarkiverse.modulith.core.ApplicationModules;
import io.quarkiverse.modulith.core.ApplicationRuntime;
import io.quarkiverse.modulith.core.JavaType;

/**
 * Answers from the runtime model and the initializer log, so the tests can check them in the JVM and natively.
 */
@Path("/runtime")
public class RuntimeResource {

    /**
     * Lookups of a Spring Modulith annotation type and a jspecify annotation, positive controls that must be found, and
     * of the Spring Boot and Spring Framework classes Spring Modulith's annotations refer to, which must not. Each name
     * is a constant, so the native image build resolves the lookup against the class path of the image: the native
     * executable reports which of these classes were on that class path, as the JVM reports which are on its own.
     */
    static final List<ClassLookup> LOOKUPS = List.of(
            () -> Class.forName("org.springframework.modulith.PackageInfo", false, RuntimeResource.class.getClassLoader()),
            () -> Class.forName("org.jspecify.annotations.NullMarked", false, RuntimeResource.class.getClassLoader()),
            () -> Class.forName("org.springframework.core.annotation.AliasFor", false,
                    RuntimeResource.class.getClassLoader()),
            () -> Class.forName("org.springframework.boot.autoconfigure.SpringBootApplication", false,
                    RuntimeResource.class.getClassLoader()),
            () -> Class.forName("org.springframework.context.ApplicationContext", false,
                    RuntimeResource.class.getClassLoader()),
            () -> Class.forName("org.springframework.transaction.annotation.Transactional", false,
                    RuntimeResource.class.getClassLoader()));

    @Inject
    ApplicationModules modules;

    @Inject
    ApplicationRuntime runtime;

    @Inject
    Initializations initializations;

    @GET
    @Produces(MediaType.TEXT_PLAIN)
    public String describe() {
        ApplicationModule billing = modules.getModuleByName("billing").orElseThrow();
        ApplicationModule customer = modules.getModuleByName("customer").orElseThrow();
        return String.join("\n",
                "initializers: " + String.join(", ", initializations.modules()),
                "modules: " + modules.stream().map(ApplicationModule::getName).collect(Collectors.joining(", ")),
                "module of InvoiceService: " + modules.getModuleForType(getClass().getPackageName()
                        + ".billing.InvoiceService").map(ApplicationModule::getName).orElse("none"),
                "billing depends on: " + billing.getDirectDependencies(modules).uniqueModules().stream()
                        .map(ApplicationModule::getName).sorted().collect(Collectors.joining(", ")),
                "customer internals: " + customer.getInternalTypes().stream().map(JavaType::getName).sorted()
                        .collect(Collectors.joining(", ")),
                "main class: " + runtime.getMainApplicationClass().map(Class::getName).orElse("none"),
                "main class carries spring @Modulith: " + runtime.getMainApplicationClass()
                        .map(it -> it.isAnnotationPresent(Modulith.class)).orElse(false),
                "classes found: " + LOOKUPS.stream().map(RuntimeResource::find).flatMap(Optional::stream)
                        .map(Class::getName).collect(Collectors.joining(", ", "[", "]")));
    }

    private static Optional<Class<?>> find(ClassLookup lookup) {
        try {
            return Optional.of(lookup.load());
        } catch (ClassNotFoundException e) {
            return Optional.empty();
        }
    }
}
