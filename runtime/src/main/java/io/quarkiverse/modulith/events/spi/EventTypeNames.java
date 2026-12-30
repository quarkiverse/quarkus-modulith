package io.quarkiverse.modulith.events.spi;

import java.util.Arrays;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Compares a loaded event class with an event type the build recorded by name. The comparison walks the superclasses
 * and interfaces of the class and compares names, so it loads no other class, initializes none and needs no reflection
 * registration in native executables.
 * <p>
 * This is a service provider interface for Quarkus Modulith extensions, not for applications.
 */
public final class EventTypeNames {

    private static final String OBJECT = "java.lang.Object";
    private static final String ARRAY_PREFIX = "[";
    private static final String REFERENCE_ARRAY_PREFIX = "[L";
    private static final Set<String> ARRAY_INTERFACES = Set.of("java.lang.Cloneable", "java.io.Serializable");
    private static final Map<String, String> WRAPPERS = Map.of("boolean", "java.lang.Boolean", "byte", "java.lang.Byte",
            "short", "java.lang.Short", "char", "java.lang.Character", "int", "java.lang.Integer", "long",
            "java.lang.Long", "float", "java.lang.Float", "double", "java.lang.Double");

    private EventTypeNames() {
    }

    /**
     * @param event the event, may be {@code null}
     * @param typeName the name of an event type as the build records it, see {@link #isSubtype(Class, String)}
     * @return whether the event is an instance of the named type; {@code false} for {@code null}
     */
    public static boolean isInstance(Object event, String typeName) {
        return Objects.nonNull(event) && isSubtype(event.getClass(), typeName);
    }

    /**
     * @param type the class of an event
     * @param typeName the name of a class, an interface, a primitive type (which stands for its wrapper, as an event
     *        is always an object) or an array type in the form {@link Class#getName()} returns
     * @return whether the class is the named type or one of its subtypes
     */
    public static boolean isSubtype(Class<?> type, String typeName) {
        return matches(type, WRAPPERS.getOrDefault(typeName, typeName));
    }

    private static boolean matches(Class<?> type, String name) {
        if (OBJECT.equals(name) || type.getName().equals(name)) {
            return true;
        }
        if (type.isArray()) {
            Class<?> component = type.getComponentType();
            return ARRAY_INTERFACES.contains(name)
                    || name.startsWith(ARRAY_PREFIX) && !component.isPrimitive()
                            && matches(component, componentName(name));
        }
        return Stream.concat(Stream.ofNullable(type.getSuperclass()), Arrays.stream(type.getInterfaces()))
                .anyMatch(supertype -> matches(supertype, name));
    }

    /**
     * @return the component type name of {@code [Lcom.acme.Order;} ({@code com.acme.Order}), of {@code [[I}
     *         ({@code [I}), and for {@code [I} a name no reference type has
     */
    private static String componentName(String arrayName) {
        return arrayName.startsWith(REFERENCE_ARRAY_PREFIX) ? arrayName.substring(2).replace(";", "")
                : arrayName.substring(1);
    }
}
