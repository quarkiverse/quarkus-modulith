package io.quarkiverse.modulith.moments.deployment;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.logging.LogRecord;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.moments.support.Moments;
import io.quarkus.scheduler.Scheduler;
import io.quarkus.test.QuarkusExtensionTest;

class SchedulerDisabledTest {

    @RegisterExtension
    static final QuarkusExtensionTest unitTest = new QuarkusExtensionTest()
            .withEmptyApplication()
            .overrideConfigKey("quarkus.modulith.docs.enabled", "false")
            .overrideConfigKey("quarkus.http.test-port", "0")
            .overrideConfigKey("quarkus.scheduler.enabled", "false")
            .setLogRecordPredicate(record -> record.getLoggerName().startsWith("io.quarkiverse.modulith.moments"))
            .assertLogRecords(records -> assertThat(records).extracting(LogRecord::getMessage)
                    .containsExactly(
                            "The scheduler is not running, so Moments publishes no passage of time events on its own"));

    @Inject
    Scheduler scheduler;

    @Inject
    Moments moments;

    @Test
    void registersNoJob() {
        // act
        boolean started = scheduler.isStarted();

        // assert
        assertThat(started).isFalse();
        assertThat(moments.getTasksToBeScheduled()).hasSize(2);
    }
}
