package io.quarkiverse.modulith.observability.deployment.types.a;

import java.util.List;

/**
 * A generic class and its subclass as member classes. Spring Modulith binds a type variable of a method to the type
 * argument of the class type variable of the same name only when the declaring class is not a member class.
 */
public final class Nesting {

    private Nesting() {
    }

    public abstract static class Base<T> {

        public void base(T value) {
        }

        public <T> void shadow(T value, List<T> values) {
        }
    }

    public static class Impl extends Base<String> {
    }
}
