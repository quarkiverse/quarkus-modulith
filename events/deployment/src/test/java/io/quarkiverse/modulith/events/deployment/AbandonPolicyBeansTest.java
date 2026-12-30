package io.quarkiverse.modulith.events.deployment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import jakarta.enterprise.event.Event;
import jakarta.inject.Inject;

import org.assertj.core.groups.Tuple;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.events.AbandonedEventPublications;
import io.quarkiverse.modulith.events.EventPublication;
import io.quarkiverse.modulith.events.EventPublication.Status;
import io.quarkiverse.modulith.events.FailedEventPublications;
import io.quarkiverse.modulith.events.ResubmissionOptions;
import io.quarkiverse.modulith.events.core.TargetEventPublication;
import io.quarkiverse.modulith.events.deployment.abandon.AbandonAtOncePolicy;
import io.quarkiverse.modulith.events.deployment.memory.Charged;
import io.quarkiverse.modulith.events.deployment.memory.FlakyListener;
import io.quarkiverse.modulith.events.deployment.memory.MemoryRepository;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * Abandon policies are plain beans nothing else injects: the registry finds them, asks them by priority and falls back
 * to {@code abandon-after-attempts}.
 */
public class AbandonPolicyBeansTest {

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addPackage(Charged.class.getPackage())
                    .addPackage(AbandonAtOncePolicy.class.getPackage()))
            .overrideConfigKey("quarkus.modulith.base-package", Charged.class.getPackageName())
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false")
            .overrideConfigKey("quarkus.http.test-port", "0")
            .overrideConfigKey("quarkus.modulith.events.resubmission.abandon-after-attempts", "2");

    @Inject
    Event<Charged> events;

    @Inject
    MemoryRepository repository;

    @Inject
    FailedEventPublications failed;

    @Inject
    AbandonedEventPublications abandoned;

    @Test
    void asksThePolicyBeansByPriorityAndThenTheAttemptLimit() {
        // arrange
        FlakyListener.HANDLED.clear();
        FlakyListener.FAILURES.set(Integer.MAX_VALUE);

        // act
        events.fire(new Charged("spam-1"));
        events.fire(new Charged("vip-1"));
        events.fire(new Charged("plain-1"));
        await().atMost(Duration.ofSeconds(10))
                .untilAsserted(() -> assertThat(statuses()).containsExactlyInAnyOrder(tuple("spam-1", Status.ABANDONED, 1),
                        tuple("vip-1", Status.FAILED, 1), tuple("plain-1", Status.FAILED, 1)));
        int resubmitted = failed.resubmit(ResubmissionOptions.defaults());

        // assert
        assertThat(resubmitted).isEqualTo(2);
        await().atMost(Duration.ofSeconds(10))
                .untilAsserted(() -> assertThat(statuses()).containsExactlyInAnyOrder(tuple("spam-1", Status.ABANDONED, 1),
                        tuple("vip-1", Status.FAILED, 2), tuple("plain-1", Status.ABANDONED, 2)));
        assertThat(abandoned.findAll()).extracting(p -> ((Charged) p.getEvent()).id(), EventPublication::getStatus)
                .containsExactlyInAnyOrder(tuple("spam-1", Status.ABANDONED), tuple("plain-1", Status.ABANDONED));
        assertThat(failed.resubmit(ResubmissionOptions.defaults())).as("only the retained publication is left").isEqualTo(1);
        assertThat(FlakyListener.HANDLED).isEmpty();
    }

    private List<Tuple> statuses() {
        List<TargetEventPublication> all = new ArrayList<>(repository.findIncompletePublications());
        all.addAll(repository.findAbandonedPublications());
        return all.stream().map(p -> tuple(((Charged) p.getEvent()).id(), p.getStatus(), p.getCompletionAttempts()))
                .toList();
    }
}
