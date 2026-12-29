package io.quarkiverse.modulith.events.deployment.externalization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.jboss.jandex.DotName;
import org.jboss.jandex.Index;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import io.quarkiverse.modulith.events.deployment.externalization.fixtures.scan.Routed;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.scan.RoutedEvent;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.transport.CustomTransport;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.transport.OtherProducers;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.transport.TransportField;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.transport.TransportMethod;
import io.quarkiverse.modulith.events.externalization.EventExternalizationTransport;

class ExternalizationProcessorHelpersTest {

    @Test
    void detectsTransportsOfTheApplication() throws IOException {
        // act
        boolean implementation = ExternalizationProcessor.hasApplicationTransport(
                Index.of(EventExternalizationTransport.class, CustomTransport.class));
        boolean method = ExternalizationProcessor.hasApplicationTransport(Index.of(TransportMethod.class));
        boolean field = ExternalizationProcessor.hasApplicationTransport(Index.of(TransportField.class));
        boolean otherProducers = ExternalizationProcessor.hasApplicationTransport(Index.of(OtherProducers.class));
        boolean nothing = ExternalizationProcessor.hasApplicationTransport(Index.of(new Class<?>[0]));

        // assert
        assertThat(implementation).isTrue();
        assertThat(method).isTrue();
        assertThat(field).isTrue();
        assertThat(otherProducers).isFalse();
        assertThat(nothing).isFalse();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', nullValues = "null", value = {
            "com.acme.order.OrderPlaced|''|com.acme|order.OrderPlaced",
            "com.acme.OrderPlaced|''|com.acme|OrderPlaced",
            "com.acme.order.OrderPlaced|::{event.id}|com.acme|order.OrderPlaced",
            "com.acmeorder.OrderPlaced|''|com.acme|com.acmeorder.OrderPlaced",
            "com.acme.order.OrderPlaced|''|null|com.acme.order.OrderPlaced",
            "OrderPlaced|''|com.acme|OrderPlaced",
            "com.acme.order.OrderPlaced|orders::{event.id}|com.acme|orders",
            "com.acme.order.OrderPlaced|#{#this.topic()}|com.acme|null",
            "com.acme.order.OrderPlaced|{event.topic}::key|com.acme|null"
    })
    void computesTheStaticTarget(String type, String declaration, String basePackage, String expected) {
        // act
        Optional<String> target = ExternalizationProcessor.staticTarget(type, declaration,
                Optional.ofNullable(basePackage));

        // assert
        assertThat(target.orElse(null)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "com.acme.A,com.acme.B|com.acme.A|true|com.acme.A",
            "com.acme.A,com.acme.B|com.acme.A|false|com.acme.A,com.acme.B",
            "java.lang.Object|com.acme.A|true|com.acme.A",
            "java.lang.Object|com.acme.A|false|java.lang.Object"
    })
    void decidesWhichEventTypesCanBeExternalized(String observed, String externalized, boolean defaultConfiguration,
            String expected) {
        // arrange
        Set<DotName> observedTypes = Arrays.stream(observed.split(",")).map(DotName::createSimple)
                .collect(Collectors.toSet());

        // act
        Set<String> types = ExternalizationProcessor.externalizableTypes(observedTypes, Set.of(externalized),
                defaultConfiguration);
        ExternalizableEventTypesBuildItem item = new ExternalizableEventTypesBuildItem(types);

        // assert
        assertThat(types).containsExactlyInAnyOrder(expected.split(","));
        assertThat(item.getTypeNames()).isEqualTo(types);
        assertThat(item.isRestricted()).isEqualTo(!expected.equals("java.lang.Object"));
    }

    @Test
    void readsTheRoutingAnnotations() throws IOException {
        // arrange
        Index index = Index.of(Routed.class, RoutedEvent.class);

        // act
        Set<DotName> annotations = ExternalizationProcessor.routingAnnotations(
                List.of(" " + Routed.class.getName() + " "), index);
        Set<DotName> none = ExternalizationProcessor.routingAnnotations(List.of(), index);

        // assert
        assertThat(annotations).containsExactly(DotName.createSimple(Routed.class));
        assertThat(none).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = { "com.acme.Missing",
            "io.quarkiverse.modulith.events.deployment.externalization.fixtures.scan.RoutedEvent" })
    void rejectsRoutingAnnotationsThatAreNoAnnotationTypes(String name) throws IOException {
        // arrange
        Index index = Index.of(Routed.class, RoutedEvent.class);

        // act & assert
        assertThatThrownBy(() -> ExternalizationProcessor.routingAnnotations(List.of(name), index))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("quarkus.modulith.events.externalization.routing-annotations names " + name
                        + ", which is not an annotation type on the class path");
    }

    @Test
    void knowsTheTransportBeansEventsAreSentThrough() {
        // arrange
        ExternalizationTransportBeansBuildItem transports = new ExternalizationTransportBeansBuildItem(
                List.of("com.acme.First", "com.acme.Second"));

        // act
        boolean used = transports.uses("com.acme.Second");
        boolean unused = transports.uses("com.acme.Third");

        // assert
        assertThat(used).isTrue();
        assertThat(unused).isFalse();
        assertThat(transports.getBeanClasses()).containsExactly("com.acme.First", "com.acme.Second");
    }

    @Test
    void compilesAnExpressionDeclaredTwiceOnce() throws IOException {
        // arrange
        Index index = Index.of(RoutedEvent.class, Object.class, String.class, Record.class);
        List<String> written = new ArrayList<>();
        ExpressionCompilation compilation = new ExpressionCompilation(new RoutingExpressionCompiler(index, Map.of(),
                (name, bytes) -> written.add(name), name -> true), index);
        DotName type = DotName.createSimple(RoutedEvent.class);

        // act
        compilation.compile(type, "@Externalized", Set.of("orders::{event.id}", "{event.missing}"));
        compilation.compile(type, "The routing annotation", Set.of("{event.id}", "{inject:keys.of(event)}"));

        // assert
        assertThat(compilation.compiled()).extracting(CompiledExpression::expression).containsExactly("{event.id}");
        assertThat(written).hasSize(1);
        assertThat(compilation.beanNames()).isEmpty();
        assertThat(compilation.problems()).hasSize(2).first().asString()
                .startsWith("@Externalized on " + RoutedEvent.class.getName() + ": Invalid routing expression");
        assertThat(compilation.problems().get(1))
                .startsWith("The routing annotation on " + RoutedEvent.class.getName() + ": Invalid routing");
    }

    @Test
    void collectsTheExpressionParts() {
        // act
        Set<String> expressions = ExternalizationProcessor.expressions(Set.of("orders::{event.id}",
                "#{#this.topic()}::#{#this.key()}", "plain::key", "", "::{event.other}"));

        // assert
        assertThat(expressions).containsExactly("#{#this.key()}", "#{#this.topic()}", "{event.id}", "{event.other}");
    }
}
