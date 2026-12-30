package io.quarkiverse.modulith.it.moments.billing;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

import jakarta.inject.Inject;

import io.quarkiverse.modulith.ApplicationModuleListener;
import io.quarkiverse.modulith.moments.DayHasPassed;
import io.quarkiverse.modulith.moments.HourHasPassed;
import io.quarkiverse.modulith.moments.MonthHasPassed;
import io.quarkiverse.modulith.moments.QuarterHasPassed;
import io.quarkiverse.modulith.moments.WeekHasPassed;
import io.quarkiverse.modulith.moments.YearHasPassed;
import io.smallrye.mutiny.Uni;

/**
 * Reacts to the passage of time as a billing module would: hourly usage, daily and weekly reports, monthly invoices,
 * quarterly and yearly closing. The closings return their result, so that the packaged application also shows what
 * a listener returning a {@code CompletionStage} or a {@code Uni} does.
 */
public class BillingCalendar {

    @Inject
    ReceivedMoments received;

    @ApplicationModuleListener
    void on(HourHasPassed event) {
        received.add(event);
    }

    @ApplicationModuleListener
    void on(DayHasPassed event) {
        received.add(event);
    }

    @ApplicationModuleListener
    void on(WeekHasPassed event) {
        received.add(event);
    }

    @ApplicationModuleListener
    void on(MonthHasPassed event) {
        received.add(event);
    }

    /**
     * The closing of a quarter is done when the returned stage completes.
     */
    @ApplicationModuleListener
    CompletionStage<Void> on(QuarterHasPassed event) {
        return CompletableFuture.runAsync(() -> received.add(event));
    }

    /**
     * The closing of a year only happens when the returned {@code Uni} is subscribed.
     */
    @ApplicationModuleListener
    Uni<Void> on(YearHasPassed event) {
        return Uni.createFrom().voidItem().invoke(() -> received.add(event));
    }
}
