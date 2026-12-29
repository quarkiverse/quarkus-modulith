package io.quarkiverse.modulith.observability.deployment.types.a;

import java.util.List;
import java.util.Map;

public abstract class GenericBase<T, U extends Number> {

    public void base(T value, List<T> values, U number, T[] array, Map<String, ? extends T> map) {
    }

    public <T> void shadow(T value, List<T> values) {
    }

    public <V extends T> void dependent(V value, List<? extends T> upper, List<? super U> lower) {
    }
}
