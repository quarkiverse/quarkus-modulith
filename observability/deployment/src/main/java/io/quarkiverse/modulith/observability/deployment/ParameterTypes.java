package io.quarkiverse.modulith.observability.deployment;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.jboss.jandex.ClassInfo;
import org.jboss.jandex.DotName;
import org.jboss.jandex.IndexView;
import org.jboss.jandex.MethodInfo;
import org.jboss.jandex.Type;
import org.jboss.jandex.TypeVariable;

import io.quarkiverse.modulith.docs.TypeNames;

/**
 * Renders the parameter types of observed methods like Spring Modulith's {@code DefaultObservedModule.format} does with
 * {@code FormattableType.of(ResolvableType.forMethodParameter(method, index, beanClass))}:
 * <ul>
 * <li>type arguments are rendered, {@code j.u.Map<j.l.String, j.l.Integer>};</li>
 * <li>a wildcard or type variable stands for its bound, {@code ? extends Number}, {@code ? super Number} and
 * {@code T extends Number} for {@code j.l.Number}, and for {@code ?} without one;</li>
 * <li>a type variable of a superclass stands for the type argument the bean class binds it to;</li>
 * <li>a type variable of a method that has the name of a type variable of its class stands for that one's type
 * argument too, unless the class is a member class: Spring's {@code ResolvableType} falls back to the name of the
 * variable for a class that has no owner type;</li>
 * <li>a type variable that occurs in its own bound ends there, {@code T extends Comparable<T>} is
 * {@code j.l.Comparable<j.l.Comparable>};</li>
 * <li>a raw use of a generic type lists its type parameters, {@code j.u.List<?>};</li>
 * <li>arrays keep their dimensions and lose the type arguments of their component, {@code j.u.List[]};</li>
 * <li>a type without a package, a primitive type or a class of the unnamed package, has no type arguments.</li>
 * </ul>
 * Types of the module are abbreviated relative to its base package, other types package by package.
 */
final class ParameterTypes {

    private static final DotName OBJECT = DotName.createSimple(Object.class.getName());
    private static final String ARRAY = "[]";

    private final IndexView types;
    private final String basePackage;

    /**
     * @param types knows the type parameters of the classes used without type arguments
     * @param basePackage the base package of the module the observed bean belongs to
     */
    ParameterTypes(IndexView types, String basePackage) {
        this.types = types;
        this.basePackage = basePackage;
    }

    /**
     * @param type a parameter type of the method
     * @param method a method the given class declares
     * @param declaringClass the class declaring the method, as seen from the bean class
     */
    String render(Type type, MethodInfo method, Declaring declaringClass) {
        Map<String, Formatted> bindings = new HashMap<>(declaringClass.bindings());
        if (declaringClass.type().nestingType() == ClassInfo.NestingType.INNER) {
            method.typeParameters().forEach(it -> bindings.remove(it.identifier()));
        }
        return render(format(type, bindings, new HashSet<>()), true);
    }

    /**
     * @return the bean class, whose own type variables are not bound
     */
    static Declaring bean(ClassInfo beanClass) {
        return new Declaring(beanClass, Map.of());
    }

    /**
     * @param superclass the superclass of the given class, as the index knows it
     * @return the superclass with its type variables bound to the type arguments the given class extends it with
     */
    Declaring superclass(Declaring type, ClassInfo superclass) {
        Type extended = type.type().superClassType();
        Map<String, Formatted> bindings = new HashMap<>();
        if (extended.kind() == Type.Kind.PARAMETERIZED_TYPE) {
            List<Type> arguments = extended.asParameterizedType().arguments();
            List<TypeVariable> parameters = superclass.typeParameters();
            for (int i = 0; i < Math.min(arguments.size(), parameters.size()); i++) {
                bindings.put(parameters.get(i).identifier(), format(arguments.get(i), type.bindings(), new HashSet<>()));
            }
        }
        return new Declaring(superclass, bindings);
    }

    private Formatted format(Type type, Map<String, Formatted> bindings, Set<String> inProgress) {
        return switch (type.kind()) {
            case TYPE_VARIABLE -> variable(type.asTypeVariable().identifier(), type.asTypeVariable().bounds(), bindings,
                    inProgress);
            case TYPE_VARIABLE_REFERENCE -> variable(type.asTypeVariableReference().identifier(),
                    type.asTypeVariableReference().follow().bounds(), bindings, inProgress);
            case UNRESOLVED_TYPE_VARIABLE -> variable(type.asUnresolvedTypeVariable().identifier(), List.of(), bindings,
                    inProgress);
            case WILDCARD_TYPE -> bound(type).map(it -> format(it, bindings, inProgress)).orElse(Formatted.WILDCARD);
            case ARRAY -> array(format(type.asArrayType().elementType(), bindings, inProgress),
                    type.asArrayType().deepDimensions());
            case PARAMETERIZED_TYPE -> new Formatted(type.name().toString(), type.asParameterizedType().arguments()
                    .stream().map(it -> format(it, bindings, inProgress)).toList());
            case CLASS -> new Formatted(type.name().toString(), typeParameters(type.name()).stream()
                    .map(it -> format(it, Map.of(), inProgress)).toList());
            default -> new Formatted(type.name().toString(), List.of());
        };
    }

    /**
     * @return what the type variable stands for: the type argument it is bound to, else its first bound, without type
     *         arguments when the bound is being rendered already
     */
    private Formatted variable(String identifier, List<Type> bounds, Map<String, Formatted> bindings,
            Set<String> inProgress) {
        Formatted bound = bindings.get(identifier);
        if (Objects.nonNull(bound)) {
            return bound;
        }
        Optional<Type> first = bounds.stream().findFirst().filter(it -> !isObject(it));
        if (first.isEmpty()) {
            return Formatted.WILDCARD;
        }
        if (!inProgress.add(identifier)) {
            return new Formatted(first.get().name().toString(), List.of());
        }
        try {
            return format(first.get(), bindings, inProgress);
        } finally {
            inProgress.remove(identifier);
        }
    }

    /**
     * @return the upper bound of the wildcard unless it is {@code Object}, else its lower bound
     */
    private static Optional<Type> bound(Type wildcard) {
        Type upper = wildcard.asWildcardType().extendsBound();
        return isObject(upper) ? Optional.ofNullable(wildcard.asWildcardType().superBound()) : Optional.of(upper);
    }

    /**
     * @return whether the type is the class {@code Object}, not a type variable that erases to it
     */
    private static boolean isObject(Type type) {
        return type.kind() == Type.Kind.CLASS && OBJECT.equals(type.name());
    }

    private static Formatted array(Formatted element, int dimensions) {
        return element.isWildcard() ? element : new Formatted(element.name() + ARRAY.repeat(dimensions), List.of());
    }

    private List<TypeVariable> typeParameters(DotName type) {
        return Optional.ofNullable(types.getClassByName(type)).map(ClassInfo::typeParameters).orElse(List.of());
    }

    /**
     * @param inModule whether type arguments are abbreviated relative to the module too: Spring Modulith does that
     *        below a type of a sub-package of the module only
     */
    private String render(Formatted type, boolean inModule) {
        if (type.isWildcard()) {
            return type.name();
        }
        String packageName = TypeNames.packageOf(type.name());
        if (packageName.isEmpty()) {
            return TypeNames.shortName(type.name());
        }
        boolean relative = inModule && !basePackage.isEmpty() && !basePackage.equals(packageName)
                && packageName.startsWith(basePackage);
        String name = inModule ? TypeNames.abbreviate(type.name(), basePackage, true) : TypeNames.abbreviate(type.name());
        return type.generics().isEmpty() ? name
                : name + type.generics().stream().map(it -> render(it, relative))
                        .collect(Collectors.joining(", ", "<", ">"));
    }

    /**
     * A class of the hierarchy of an observed bean.
     *
     * @param type the class
     * @param bindings what the type variables of the class stand for in the bean class
     */
    record Declaring(ClassInfo type, Map<String, Formatted> bindings) {
    }

    /**
     * A type to render.
     *
     * @param name the binary name of the type, with {@code []} per array dimension, or {@code ?}
     * @param generics the type arguments
     */
    record Formatted(String name, List<Formatted> generics) {

        static final Formatted WILDCARD = new Formatted("?", List.of());

        boolean isWildcard() {
            return WILDCARD.equals(this);
        }
    }
}
