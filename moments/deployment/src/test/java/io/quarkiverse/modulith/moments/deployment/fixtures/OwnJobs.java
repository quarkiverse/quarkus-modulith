package io.quarkiverse.modulith.moments.deployment.fixtures;

import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import io.quarkiverse.modulith.moments.support.Moments;
import io.quarkiverse.modulith.moments.support.MomentsProperties;
import io.quarkus.runtime.StartupEvent;
import io.quarkus.scheduler.Scheduler;

/**
 * Runs the tasks of {@link Moments} with jobs of the application, as an application that turned the built-in jobs off
 * would.
 */
@Singleton
public class OwnJobs {

    @Inject
    Moments moments;

    @Inject
    MomentsProperties properties;

    @Inject
    Scheduler scheduler;

    void schedule(@Observes StartupEvent event) {
        int index = 0;
        for (Moments.Task task : moments.getTasksToBeScheduled()) {
            scheduler.newJob("own-" + index++)
                    .setCron(task.getExpression())
                    .setTimeZone(properties.getZoneId().getId())
                    .setTask(execution -> task.getTask().run())
                    .schedule();
        }
    }
}
