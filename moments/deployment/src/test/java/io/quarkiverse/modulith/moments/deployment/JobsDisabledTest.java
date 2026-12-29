package io.quarkiverse.modulith.moments.deployment;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.logging.LogRecord;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.moments.deployment.fixtures.Jobs;
import io.quarkiverse.modulith.moments.support.Moments;
import io.quarkus.scheduler.Scheduler;
import io.quarkus.test.QuarkusExtensionTest;

class JobsDisabledTest {

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withApplicationRoot(jar -> jar.addClasses(Jobs.class))
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false")
            .overrideConfigKey("quarkus.http.test-port", "0")
            .overrideConfigKey("quarkus.modulith.moments.jobs.enabled", "false")
            .setLogRecordPredicate(record -> record.getLoggerName().startsWith("io.quarkiverse.modulith.moments"))
            .assertLogRecords(records -> assertThat(records).extracting(LogRecord::getMessage)
                    .containsExactly("%s is false, so this instance publishes no passage of time events on its own"));

    @Inject
    Scheduler scheduler;

    @Inject
    Moments moments;

    @Test
    void registersNoJobButOffersTheTasks() {
        // act
        var identities = Jobs.identities(scheduler);

        // assert
        assertThat(scheduler.isStarted()).isTrue();
        assertThat(identities).isEmpty();
        assertThat(moments.getTasksToBeScheduled()).extracting(Moments.Task::getExpression)
                .containsExactly("0 0 * * * ?", "0 0 0 * * ?");
    }
}
