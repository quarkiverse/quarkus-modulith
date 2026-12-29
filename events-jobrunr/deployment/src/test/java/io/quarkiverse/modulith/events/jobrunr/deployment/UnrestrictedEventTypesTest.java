package io.quarkiverse.modulith.events.jobrunr.deployment;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.logging.Level;
import java.util.logging.LogRecord;

import jakarta.inject.Inject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import io.quarkiverse.modulith.events.jobrunr.deployment.fixtures.shop.order.OrderNoted;
import io.quarkiverse.modulith.events.jobrunr.deployment.fixtures.support.OpenExternalization;
import io.quarkiverse.modulith.events.jobrunr.deployment.fixtures.support.RecordingJobRunrTransport;
import io.quarkiverse.modulith.events.jobrunr.runtime.ExternalizationJobRequest;
import io.quarkiverse.modulith.events.jobrunr.runtime.ExternalizationJobRequestHandler;
import io.quarkus.test.QuarkusExtensionTest;

/**
 * An application that fires events through {@code Event<Object>} and selects them with its own configuration can
 * externalize any type, so the build warns that jobs are not restricted to known event types.
 */
class UnrestrictedEventTypesTest {

    @RegisterExtension
    static final QuarkusExtensionTest test = JobRunrApps.app("outbox", RecordingJobRunrTransport.class,
            OpenExternalization.class)
            .setLogRecordPredicate(record -> record.getLevel().equals(Level.WARNING)
                    && record.getLoggerName().equals(EventsJobrunrProcessor.class.getName()))
            .assertLogRecords(records -> assertThat(records).extracting(LogRecord::getMessage)
                    .containsExactly("The application fires events through Event<Object> and declares its own"
                            + " EventExternalizationConfiguration, so any event type may be externalized and JobRunr"
                            + " externalization jobs are not restricted to known event types: inject Event<X> of the"
                            + " event types instead"));

    @Inject
    ExternalizationJobRequestHandler handler;

    @Inject
    RecordingJobRunrTransport transport;

    @Test
    void runsAJobOfAnyEventType() throws ClassNotFoundException {
        // arrange
        ExternalizationJobRequest request = new ExternalizationJobRequest(RecordingJobRunrTransport.class.getName(),
                OrderNoted.class.getName(), "{\"id\":\"n-1\"}");

        // act
        handler.run(request);

        // assert
        assertThat(transport.delivered()).containsExactly(new OrderNoted("n-1"));
    }
}
