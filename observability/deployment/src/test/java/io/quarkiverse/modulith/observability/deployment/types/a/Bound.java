package io.quarkiverse.modulith.observability.deployment.types.a;

import java.util.List;
import java.util.Map;

import io.quarkiverse.modulith.observability.deployment.types.a.sub.Detail;
import io.quarkiverse.modulith.observability.deployment.types.a.sub.Holder;

public class Bound extends GenericBase<String, Integer> {

    public void upperBound(List<? extends Number> numbers) {
    }

    public void lowerBound(List<? super Integer> numbers) {
    }

    public void unbounded(List<?> values) {
    }

    public <T extends Number> void variable(T number) {
    }

    public <T extends Number> void variableArgument(List<T> numbers) {
    }

    public <T> void unboundedVariable(T value, T[] values) {
    }

    public <T extends Number> void variableArray(T[] numbers) {
    }

    public void genericArray(List<String>[] names, List<? extends Number>[] numbers) {
    }

    public void arrays(String[][] matrix, int[] numbers, int number) {
    }

    public void nested(Map<String, List<Map<Integer, ? extends CharSequence>>> values) {
    }

    public <T extends Action<T>> void selfBounded(T action, List<T> actions) {
    }

    public <E extends Enum<E>> void enumBounded(E value, E[] values) {
    }

    public <V extends Map<String, V>> void selfBoundedArgument(V tree) {
    }

    @SuppressWarnings("rawtypes")
    public void raw(List values, Enum value) {
    }

    public void nestedType(Map.Entry<String, Integer> entry) {
    }

    public <T extends List<String>> void boundedByGeneric(T names) {
    }

    public void wildcardOfGeneric(List<? extends List<String>> names) {
    }

    public void classOf(Class<? extends Number> type) {
    }

    public <T extends Runnable & Comparable<T>> void intersection(T task) {
    }

    public void moduleTypes(Holder<Detail> holder, Wrapper<Detail> wrapper, List<Detail> details, Detail[] array,
            Wrapper<Holder<Detail>> nested) {
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Bound;
    }

    @Override
    public int hashCode() {
        return 1;
    }

    @Override
    public String toString() {
        return "Bound";
    }

    public boolean equals(Bound other) {
        return true;
    }

    public int hashCode(int seed) {
        return seed;
    }

    public String toString(String prefix) {
        return prefix;
    }
}
