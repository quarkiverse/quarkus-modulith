package io.quarkiverse.modulith.observability.deployment;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.micrometer.core.instrument.MeterRegistry;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.sdk.trace.data.SpanData;
import io.quarkiverse.modulith.observability.deployment.app.ObservedApplication;
import io.quarkiverse.modulith.observability.deployment.app.order.OrderService;
import io.quarkus.test.QuarkusExtensionTest;

public class ObservationConventionTest {

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addPackages(true, ObservedApplication.class.getPackage())
                    .addClasses(TestTelemetry.class, TestConvention.class))
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false")
            .overrideConfigKey("quarkus.modulith.observability.metrics.invocations.include-active-long-task-timer",
                    "true");

    @Inject
    OrderService orders;

    @Inject
    MeterRegistry meters;

    @Test
    void namesAndTagsSpansAndTimersAsTheConventionBeanSays() {
        // arrange
        TestTelemetry.SPANS.reset();
        meters.clear();

        // act
        orders.complete("1", List.of("a"), new int[] { 1 });

        // assert
        Map<String, SpanData> spans = TestTelemetry.SPANS.getFinishedSpanItems().stream()
                .collect(Collectors.toMap(SpanData::getName, it -> it));
        assertThat(spans).containsOnlyKeys("order:complete", "inventory:on", "inner");
        assertThat(spans.get("order:complete").getAttributes().asMap()).isEqualTo(Attributes.builder()
                .put("app.module", "order").put("app.method", "complete").build().asMap());
        assertThat(spans.get("inner").getAttributes().asMap()).isEqualTo(Attributes.builder()
                .put("module.identifier", "inventory").build().asMap());
        assertThat(meters.get("app.module.calls").tags("app.module", "order", "error", "none").timer().count())
                .isEqualTo(1);
        assertThat(meters.get("app.module.calls.active").tags("app.module", "inventory").longTaskTimer().activeTasks())
                .isZero();
        assertThat(meters.find("module.invocations").timers()).isEmpty();
    }
}
