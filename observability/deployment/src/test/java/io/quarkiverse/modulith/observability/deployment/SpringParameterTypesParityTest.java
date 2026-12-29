package io.quarkiverse.modulith.observability.deployment;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.jboss.jandex.Index;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.core.ResolvableType;
import org.springframework.modulith.core.FormattableType;

/**
 * Renders the parameter types of the fixture methods with Spring Modulith 2.2.0, the way its
 * {@code DefaultObservedModule.format} does, and with {@link ParameterTypes}, and compares the results.
 * <p>
 * Spring Modulith caches a formatted type by {@code ResolvableType.toString()}, which is {@code ?} for every type
 * variable the bean class does not bind, whatever its bound. In one JVM it therefore renders every such variable like
 * the first one it formatted, and {@code List<T extends Number>} like the first of {@code List<?>} and it. Only
 * {@code variable} and {@code variableArray} have such a parameter here; the other signatures with bounded type
 * variables, the type parameters of a raw {@code Enum} included, are pinned in {@link ParameterTypesTest} to what
 * Spring Modulith renders for each of them first.
 */
class SpringParameterTypesParityTest {

    @ParameterizedTest
    @CsvSource({
            "Bound, upperBound",
            "Bound, lowerBound",
            "Bound, unbounded",
            "Bound, variable",
            "Bound, unboundedVariable",
            "Bound, variableArray",
            "Bound, genericArray",
            "Bound, arrays",
            "Bound, nested",
            "Bound, nestedType",
            "Bound, wildcardOfGeneric",
            "Bound, classOf",
            "Bound, moduleTypes",
            "Bound, base",
            "Bound, shadow",
            "OpenBound, base",
            "OpenBound, shadow",
            "RawBound, shadow",
            "Nesting$Impl, base",
            "Nesting$Impl, shadow" })
    void rendersParameterTypesLikeSpringModulith(String bean, String name) throws IOException, ClassNotFoundException {
        // arrange
        Class<?> type = Class.forName(ParameterTypesTest.A + "." + bean);
        Method method = Arrays.stream(type.getMethods()).filter(it -> it.getName().equals(name)).findFirst()
                .orElseThrow();
        Index index = ParameterTypesTest.index();

        // act
        String spring = IntStream.range(0, method.getParameterCount())
                .mapToObj(it -> FormattableType.of(ResolvableType.forMethodParameter(method, it, type))
                        .getAbbreviatedFullName())
                .collect(Collectors.joining(", ", "(", ")"));
        String quarkus = ParameterTypesTest.parameters(new ParameterTypes(index, ""), index, type.getName(), name);

        // assert
        assertThat(quarkus).isEqualTo(spring);
    }
}
