package io.quarkiverse.modulith.moments.deployment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.time.Duration;
import java.time.LocalDateTime;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.moments.SecondHasPassed;
import io.quarkiverse.modulith.moments.deployment.fixtures.Jobs;
import io.quarkiverse.modulith.moments.deployment.fixtures.OwnJobs;
import io.quarkiverse.modulith.moments.deployment.fixtures.RecordedMoments;
import io.quarkiverse.modulith.moments.deployment.fixtures.TestClock;
import io.quarkus.scheduler.Scheduler;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * An application that turns the built-in jobs off and schedules {@code Moments.getTasksToBeScheduled()} itself.
 */
class OwnSchedulerTest {

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(
                    jar -> jar.addClasses(RecordedMoments.class, TestClock.class, Jobs.class, OwnJobs.class))
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false")
            .overrideConfigKey("quarkus.http.test-port", "0")
            .overrideConfigKey("quarkus.modulith.moments.granularity", "seconds")
            .overrideConfigKey("quarkus.modulith.moments.jobs.enabled", "false");

    @Inject
    Scheduler scheduler;

    @Inject
    RecordedMoments recorded;

    @Test
    void publishesFromTheJobsOfTheApplication() {
        // act
        await().atMost(Duration.ofSeconds(30)).until(() -> !recorded.events().isEmpty());

        // assert
        assertThat(Jobs.identities(scheduler)).containsExactly("own-0", "own-1", "own-2", "own-3");
        assertThat(recorded.events()).contains(SecondHasPassed.of(LocalDateTime.of(2026, 3, 31, 21, 58, 29)));
    }
}
