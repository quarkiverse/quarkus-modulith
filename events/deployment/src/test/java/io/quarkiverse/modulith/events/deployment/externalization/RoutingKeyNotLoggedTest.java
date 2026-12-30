package io.quarkiverse.modulith.events.deployment.externalization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.LogRecord;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.events.deployment.externalization.fixtures.shop.order.OrderPlaced;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.shop.order.OrderService;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.support.ExternalizedEvents;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.support.FailingObserver;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.support.RecordingTransport;
import io.quarkiverse.modulith.events.deployment.externalization.fixtures.support.SentMessage;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * The routing key is event data: the log names the target an event goes to, never the key, at any level.
 */
class RoutingKeyNotLoggedTest {

    private static final String KEY = "customer-4711-secret";
    private static final String EXTENSION = "io.quarkiverse.modulith";
    private static final String CATEGORY = EXTENSION + ".events.externalization";

    @RegisterExtension
    static final QuarkusExtensionTest test = new QuarkusExtensionTest()
            .withApplicationRoot(archive -> archive.addPackages(true, OrderPlaced.class.getPackage().getName())
                    .addClasses(RecordingTransport.class, SentMessage.class, ExternalizedEvents.class,
                            FailingObserver.class))
            .overrideConfigKey("quarkus.modulith.base-package",
                    "io.quarkiverse.modulith.events.deployment.externalization.fixtures.shop")
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false")
            .overrideConfigKey("quarkus.log.category.\"" + EXTENSION + "\".level", "DEBUG")
            .setLogRecordPredicate(record -> record.getLoggerName().startsWith(EXTENSION))
            .assertLogRecords(records -> {
                assertThat(records).extracting(RoutingKeyNotLoggedTest::text)
                        .anySatisfy(text -> assertThat(text).startsWith("Externalizing an event of type %s to %s")
                                .endsWith("[" + OrderPlaced.class.getName() + ", orders]"));
                assertThat(records).extracting(RoutingKeyNotLoggedTest::textWithEveryFailure)
                        .noneSatisfy(text -> assertThat(text).contains(KEY));
                assertThat(records).filteredOn(record -> record.getLoggerName().startsWith(CATEGORY))
                        .filteredOn(record -> record.getLevel().equals(Level.SEVERE))
                        .extracting(RoutingKeyNotLoggedTest::text)
                        .containsExactly("An observer of EventExternalized failed for an event of type %s sent to %s ["
                                + OrderPlaced.class.getName() + ", orders] observer failed");
            });

    @Inject
    OrderService orders;

    @Inject
    ExternalizedEvents externalized;

    private static String text(LogRecord record) {
        return record.getMessage() + " " + Arrays.toString(record.getParameters())
                + Optional.ofNullable(record.getThrown()).map(thrown -> " " + thrown.getMessage()).orElse("");
    }

    /**
     * @return the text of the record with every failure it carries: the thrown one, its causes and the suppressed
     *         ones, each with its message
     */
    private static String textWithEveryFailure(LogRecord record) {
        Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        Deque<Throwable> pending = new ArrayDeque<>();
        Optional.ofNullable(record.getThrown()).ifPresent(pending::add);
        StringBuilder text = new StringBuilder(record.getMessage()).append(' ')
                .append(Arrays.toString(record.getParameters()));
        while (!pending.isEmpty()) {
            Throwable failure = pending.remove();
            if (seen.add(failure)) {
                text.append(' ').append(failure);
                Optional.ofNullable(failure.getCause()).ifPresent(pending::add);
                pending.addAll(List.of(failure.getSuppressed()));
            }
        }
        return text.toString();
    }

    @Test
    void logsTheTargetWithoutTheKey() {
        // act
        orders.place(new OrderPlaced(KEY, 1));

        // assert
        await().atMost(Duration.ofSeconds(5)).until(() -> externalized.received().size() == 1);
        assertThat(externalized.received().get(0).getTarget()).hasToString("orders::" + KEY);
    }
}
