package io.quarkiverse.modulith.runtime.events;

import java.util.function.Supplier;

import jakarta.enterprise.invoke.Invoker;

/**
 * A listener method that returns what the supplier gives it, a future for example.
 *
 * @param result called once per invocation
 */
record ResultInvoker(Supplier<Object> result) implements Invoker<Object, Object> {

    @Override
    public Object invoke(Object instance, Object[] arguments) {
        return result.get();
    }
}
