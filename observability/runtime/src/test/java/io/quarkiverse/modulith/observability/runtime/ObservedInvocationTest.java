package io.quarkiverse.modulith.observability.runtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import io.quarkiverse.modulith.observability.ModuleInvocation;
import io.quarkiverse.modulith.observability.ModulithObservationConvention;

class ObservedInvocationTest {

    static final ModuleInvocation CALL = new ModuleInvocation("order", "Orders", "complete", "bean",
            "Orders > c.a.o.Orders.complete()");

    @Test
    void usesTheNamesAndKeyValuesOfSpringModulithByDefault() {
        // arrange
        ModulithObservationConvention convention = new DefaultModulithObservationConvention();

        // act
        ObservedInvocation observed = ObservedInvocation.of(convention, CALL);

        // assert
        assertThat(observed).isEqualTo(new ObservedInvocation("module.invocations", "Orders > c.a.o.Orders.complete()",
                Map.of("module.identifier", "order", "module.name", "Orders", "module.invocation-type", "bean"),
                Map.of("module.method", "complete")));
    }

    @Test
    void takesWhatTheConventionOverrides() {
        // arrange
        ModulithObservationConvention convention = new TestConvention("calls", "complete an order",
                Map.of("module", "order"), Map.of());

        // act
        ObservedInvocation observed = ObservedInvocation.of(convention, CALL);

        // assert
        assertThat(observed).isEqualTo(new ObservedInvocation("calls", "complete an order", Map.of("module", "order"),
                Map.of()));
    }

    @ParameterizedTest
    @CsvSource({
            "name, getName returned null",
            "contextualName, getContextualName returned null",
            "low, getLowCardinalityKeyValues returned null",
            "high, getHighCardinalityKeyValues returned null",
            "lowKey, getLowCardinalityKeyValues returned a null key or value",
            "lowValue, getLowCardinalityKeyValues returned a null key or value",
            "highKey, getHighCardinalityKeyValues returned a null key or value",
            "highValue, getHighCardinalityKeyValues returned a null key or value" })
    void rejectsAConventionThatReturnsNull(String broken, String message) {
        // arrange
        ModulithObservationConvention convention = new TestConvention(
                broken.equals("name") ? null : "calls",
                broken.equals("contextualName") ? null : "call",
                values(broken, "low"), values(broken, "high"));

        // act
        Throwable thrown = catchThrowable(() -> ObservedInvocation.of(convention, CALL));

        // assert
        assertThat(thrown).isInstanceOf(IllegalStateException.class)
                .hasMessage(TestConvention.class.getName() + "." + message);
    }

    static Map<String, String> values(String broken, String kind) {
        if (broken.equals(kind)) {
            return null;
        }
        Map<String, String> values = new HashMap<>(Map.of("a", "b"));
        if (broken.equals(kind + "Key")) {
            values.put(null, "value");
        }
        if (broken.equals(kind + "Value")) {
            values.put("key", null);
        }
        return Collections.unmodifiableMap(values);
    }
}
