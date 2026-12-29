package io.quarkiverse.modulith.core;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The allowed dependencies of a module, explicitly declared or granted as shared modules. Like Spring Modulith's
 * {@code ApplicationModule.AllowedDependencies}.
 */
public final class AllowedDependencies implements Iterable<AllowedDependency> {

    /**
     * No dependency allowed.
     */
    static final AllowedDependencies NONE = closed(List.of());

    private final List<AllowedDependency> dependencies;
    private final boolean closed;

    private AllowedDependencies(List<AllowedDependency> dependencies, boolean closed) {
        this.dependencies = dependencies;
        this.closed = closed;
    }

    static AllowedDependencies open() {
        return new AllowedDependencies(List.of(), false);
    }

    static AllowedDependencies closed(List<AllowedDependency> dependencies) {
        return new AllowedDependencies(List.copyOf(dependencies), true);
    }

    /**
     * @param source the module declaring the dependencies
     * @param expression see {@link AllowedDependency#of(ApplicationModule, String, ApplicationModules)}
     * @return the dependencies the expression stands for, the wildcards expanded
     * @throws IllegalArgumentException if the expression is invalid
     */
    static AllowedDependencies of(ApplicationModule source, String expression, ApplicationModules modules) {
        return AllowedDependency.of(source, expression, modules);
    }

    /**
     * @return a dependency to the unnamed interface of each of the given modules
     */
    static AllowedDependencies to(Stream<ApplicationModule> modules) {
        return closed(modules.map(AllowedDependency::to).toList());
    }

    /**
     * @param others the dependencies to add
     * @return these dependencies followed by the given ones that are not present yet, as the dependencies of a module
     *         that declares its allowed dependencies. Like Spring Modulith's {@code AllowedDependencies.and(Iterable)}.
     * @throws NullPointerException if {@code others} or one of its elements is {@code null}
     */
    public AllowedDependencies and(Iterable<AllowedDependency> others) {
        Objects.requireNonNull(others, "AllowedDependencies must not be null!");
        List<AllowedDependency> result = new ArrayList<>(dependencies);
        for (AllowedDependency dependency : others) {
            Objects.requireNonNull(dependency, "AllowedDependency must not be null!");
            if (!result.contains(dependency)) {
                result.add(dependency);
            }
        }
        return closed(result);
    }

    /**
     * @return whether no dependency is listed, which means none is allowed for a module that declares its allowed
     *         dependencies, and any for one that does not
     */
    public boolean isEmpty() {
        return dependencies.isEmpty();
    }

    /**
     * @return whether the module declares its allowed dependencies
     */
    public boolean isClosed() {
        return closed;
    }

    public Stream<AllowedDependency> stream() {
        return dependencies.stream();
    }

    /**
     * @return whether the given type may be referenced
     */
    boolean isAllowedDependency(JavaType type) {
        return !closed || dependencies.stream().anyMatch(it -> it.contains(type));
    }

    @Override
    public Iterator<AllowedDependency> iterator() {
        return dependencies.iterator();
    }

    @Override
    public String toString() {
        return dependencies.isEmpty() ? "none"
                : dependencies.stream().map(AllowedDependency::toString).collect(Collectors.joining(", "));
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof AllowedDependencies that && dependencies.equals(that.dependencies);
    }

    @Override
    public int hashCode() {
        return dependencies.hashCode();
    }
}
