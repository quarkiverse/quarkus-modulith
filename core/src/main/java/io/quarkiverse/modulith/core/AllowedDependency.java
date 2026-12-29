package io.quarkiverse.modulith.core;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * One entry of a module's allowed dependencies: one interface of a module, either its unnamed interface (the base
 * package, declared as {@code module}) or one of its named interfaces ({@code module::name}). The wildcard
 * declarations {@code module::*} and {@code module::**} are expanded into one entry per interface they stand for.
 * Like Spring Modulith's {@code ApplicationModule.AllowedDependency}.
 */
public final class AllowedDependency {

    static final String INVALID_EXPLICIT_MODULE_DEPENDENCY = "Invalid explicit module dependency in %s! No module found with name '%s'.";
    static final String INVALID_NAMED_INTERFACE_DECLARATION = "No named interface named '%s' found! Original dependency declaration: %s -> %s.";
    static final String INVALID_DECLARATION_FORMAT = "Invalid allowed dependency '%s' in %s! Use module, module::name,"
            + " module::* or module::**.";

    private static final String ALL_NAMED_INTERFACES = "*";
    private static final String EVERYTHING = "**";

    private final ApplicationModule target;
    private final NamedInterface namedInterface;

    private AllowedDependency(ApplicationModule target, NamedInterface namedInterface) {
        this.target = target;
        this.namedInterface = namedInterface;
    }

    /**
     * @param source the module declaring the dependency
     * @param expression {@code module}, {@code module::name}, {@code module::*} for all named interfaces of the module
     *        (without its base package) or {@code module::**} for everything the module exposes (the base package and
     *        all named interfaces)
     * @param modules the modules to look the target up in
     * @return one dependency per interface the expression stands for, none for {@code module::*} when the module has
     *         no named interface
     * @throws IllegalArgumentException if the module or the named interface does not exist, or if the expression has
     *         more than one {@code ::} or consists of nothing else
     */
    static AllowedDependencies of(ApplicationModule source, String expression, ApplicationModules modules) {
        String[] segments = expression.split("::");
        if (segments.length == 0 || segments.length > 2) {
            throw new IllegalArgumentException(INVALID_DECLARATION_FORMAT.formatted(expression, source.getIdentifier()));
        }
        String targetModuleName = segments[0].trim();
        Optional<String> namedInterfaceName = segments.length > 1 ? Optional.of(segments[1].trim()) : Optional.empty();
        ApplicationModule target = modules.getModuleByName(targetModuleName).orElseThrow(() -> new IllegalArgumentException(
                INVALID_EXPLICIT_MODULE_DEPENDENCY.formatted(source.getIdentifier(), targetModuleName)));
        NamedInterfaces namedInterfaces = target.getNamedInterfaceDetails();
        if (namedInterfaceName.filter(ALL_NAMED_INTERFACES::equals).isPresent()) {
            return AllowedDependencies.closed(namedInterfaces.stream().filter(NamedInterface::isNamed)
                    .map(it -> new AllowedDependency(target, it)).toList());
        }
        if (namedInterfaceName.filter(EVERYTHING::equals).isPresent()) {
            return AllowedDependencies.closed(namedInterfaces.stream()
                    .map(it -> new AllowedDependency(target, it)).toList());
        }
        NamedInterface namedInterface = namedInterfaceName.map(name -> namedInterfaces.getByName(name)
                .orElseThrow(() -> new IllegalArgumentException(
                        INVALID_NAMED_INTERFACE_DECLARATION.formatted(name, source.getIdentifier(), expression))))
                .orElseGet(namedInterfaces::getUnnamedInterface);
        return AllowedDependencies.closed(List.of(new AllowedDependency(target, namedInterface)));
    }

    /**
     * @return a dependency to the unnamed interface of the given module
     */
    static AllowedDependency to(ApplicationModule module) {
        return new AllowedDependency(module, module.getNamedInterfaceDetails().getUnnamedInterface());
    }

    public ApplicationModule getTargetModule() {
        return target;
    }

    /**
     * @return the allowed interface of the target module, its unnamed interface for a plain {@code module}
     *         declaration. Always present: since 2.2 the wildcard declarations are expanded into one dependency per
     *         interface, as in Spring Modulith 2.2, whose method returns the interface itself.
     */
    public Optional<NamedInterface> getTargetNamedInterface() {
        return Optional.of(namedInterface);
    }

    boolean contains(JavaType type) {
        return namedInterface.contains(type);
    }

    @Override
    public String toString() {
        String result = target.getIdentifier().toString();
        return namedInterface.isUnnamed() ? result : result + " :: " + namedInterface.getName();
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof AllowedDependency that && target.equals(that.target)
                && namedInterface.equals(that.namedInterface);
    }

    @Override
    public int hashCode() {
        return Objects.hash(target, namedInterface);
    }
}
