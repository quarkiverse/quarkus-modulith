package io.quarkiverse.modulith.events.externalization.runtime;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.BooleanSupplier;

import jakarta.annotation.PreDestroy;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import org.jboss.logging.Logger;

import io.quarkiverse.modulith.events.EventPublication.Status;
import io.quarkiverse.modulith.events.core.EventPublicationRepository;
import io.quarkiverse.modulith.events.core.EventTypes;
import io.quarkiverse.modulith.events.core.PageCriteria;
import io.quarkiverse.modulith.events.core.TargetEventPublication;
import io.quarkiverse.modulith.events.externalization.EventExternalizer;
import io.quarkiverse.modulith.events.registry.AbandonPolicies;
import io.quarkiverse.modulith.events.spi.ListenerExecutor;
import io.quarkiverse.modulith.events.spi.SerializationFailures;
import io.quarkus.runtime.ShutdownEvent;
import io.quarkus.runtime.StartupEvent;
import io.smallrye.mutiny.Multi;
import io.smallrye.mutiny.subscription.Cancellable;

/**
 * Sends the outbox publications. Runs on a worker thread, one run at a time per instance, after each transaction that
 * recorded events, at startup and on a schedule. Each run sends the pending publications oldest first and waits for
 * each acknowledgement, so the broker sees them in order. A failed send stops the run, so that later events do not
 * overtake it, and the next run starts over with it.
 * <p>
 * Several instances may run at the same time: a publication is claimed with a conditional update before it is sent,
 * so only one instance sends it.
 * <p>
 * A publication whose event cannot be read (its type is gone, its JSON does not match) is marked failed with one more
 * attempt and skipped, so it never blocks the outbox. Publications an {@code AbandonPolicy} bean or
 * {@code quarkus.modulith.events.resubmission.abandon-after-attempts} gives up on are marked {@code ABANDONED} with a
 * conditional update and skipped as well, once no instance is sending them. A store that does not record the status
 * leaves them {@code FAILED}: they are skipped with one warning and listed by {@code AbandonedEventPublications} all
 * the same.
 */
@Singleton
public class OutboxDrain {

    private static final Logger LOG = Logger.getLogger(OutboxDrain.class);

    @Inject
    ExternalizationPublications publications;

    @Inject
    EventExternalizer externalizer;

    @Inject
    ExternalizationRuntimeConfig config;

    @Inject
    AbandonPolicies abandonPolicies;

    @Inject
    ListenerExecutor executor;

    final AtomicInteger requests = new AtomicInteger();
    final ReentrantLock running = new ReentrantLock();
    final Set<UUID> reportedAbandoned = ConcurrentHashMap.newKeySet();
    Cancellable schedule;
    volatile boolean stopped;
    volatile UUID lastFailure;

    void start(@Observes StartupEvent startup) {
        validate(config.outbox());
        schedule = Multi.createFrom().ticks().every(config.outbox().interval())
                .subscribe().with(tick -> trigger());
        trigger();
    }

    /**
     * Stops taking runs and waits up to {@code send-timeout} for the current one, which stops after the publication it
     * is sending, so that no send meets a closed datasource. Runs before the datasources close.
     */
    void onShutdown(@Observes ShutdownEvent shutdown) {
        stopped = true;
        stop();
        awaitCurrentRun(config.outbox().sendTimeout());
    }

    @PreDestroy
    void stop() {
        if (Objects.nonNull(schedule)) {
            schedule.cancel();
        }
    }

    /**
     * @return whether no run was going on, or it ended within the timeout
     */
    boolean awaitCurrentRun(Duration timeout) {
        try {
            if (running.tryLock(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
                running.unlock();
                return true;
            }
            LOG.warnf("The outbox run did not end within %s at shutdown, the publication it is sending is sent again"
                    + " once stale", timeout);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        return false;
    }

    /**
     * Asks for a run. Returns right away, the run happens on a worker thread. Requests that arrive during a run cause
     * one more run. If the executor refuses the run, the request is dropped with an error, and the next trigger asks
     * again.
     */
    public void trigger() {
        if (stopped || requests.getAndIncrement() != 0) {
            return;
        }
        try {
            executor.execute(this::drain);
        } catch (RuntimeException e) {
            requests.set(0);
            LOG.errorf(e, "Could not start an outbox run, the next trigger tries again");
        }
    }

    /**
     * Runs until no request is left. Whatever ends it, also an {@link Error}, the requests are reset so that the next
     * trigger starts a new run.
     */
    void drain() {
        running.lock();
        boolean drained = false;
        try {
            int seen;
            do {
                seen = requests.get();
                runOnce();
            } while (requests.addAndGet(-seen) != 0);
            drained = true;
        } finally {
            if (!drained) {
                requests.set(0);
            }
            running.unlock();
        }
    }

    /**
     * Sends the pending publications page by page, oldest first. Stops at the first publication it cannot claim,
     * because another instance is sending it, at the first failed send, so that later events never overtake earlier
     * ones, and at shutdown.
     */
    void runOnce() {
        try {
            ExternalizationRuntimeConfig.Outbox outbox = config.outbox();
            Duration staleAfter = outbox.sendTimeout().plus(outbox.staleAfter());
            PageCriteria page = PageCriteria.first(EventPublicationRepository.FAR_FUTURE, outbox.batchSize());
            while (!stopped) {
                List<TargetEventPublication> pending = publications.findPending(OutboxEventExternalizer.LISTENER_ID,
                        page);
                for (TargetEventPublication publication : pending) {
                    if (stopped || !process(publication, staleAfter)) {
                        return;
                    }
                }
                if (pending.size() < outbox.batchSize()) {
                    return;
                }
                page = page.next(pending.get(pending.size() - 1));
            }
        } catch (RuntimeException e) {
            LOG.errorf(e, "The outbox run failed, the next run tries again");
        }
    }

    /**
     * Reads the event before claiming the publication, so that an unreadable one is failed and skipped.
     *
     * @return whether the run goes on with the next publication
     */
    boolean process(TargetEventPublication publication, Duration staleAfter) {
        UUID id = publication.getIdentifier();
        if (abandonPolicies.shouldAbandon(publication)) {
            return abandon(publication, staleAfter);
        }
        Optional<Object> event = read(publication);
        if (!claimed(id, () -> publications.claim(id, staleAfter))) {
            return false;
        }
        if (event.isEmpty()) {
            publications.markProcessing(id);
            publications.markFailed(id);
            return true;
        }
        return send(id, event.get());
    }

    /**
     * Records that the policies gave up on the publication, guarded by the status it was read with, so that a
     * publication another instance sent, claimed or abandoned in the meantime is left alone. A claimed or processing
     * publication is only abandoned once stale: it is taken over first, like one to send. While its sender is at it,
     * the run stops there, as at any publication another instance is sending, so that later events do not overtake it
     * if that send succeeds.
     *
     * @return whether the run goes on with the next publication
     */
    private boolean abandon(TargetEventPublication publication, Duration staleAfter) {
        UUID id = publication.getIdentifier();
        if (!EventPublicationRepository.STALEABLE.contains(publication.getStatus())) {
            return abandonSettled(publication);
        }
        if (!claimed(id, () -> publications.claimStale(id, staleAfter))) {
            LOG.debugf("Outbox publication %s is given up on but still being sent", id);
            return false;
        }
        abandonTakenOver(publication);
        return true;
    }

    /**
     * A publication that could not be marked is read again. Gone from the pending ones, another instance abandoned or
     * sent it. Claimed or processing, another instance is sending it and the run stops there. Still settled, the
     * store did not record the status: it is skipped, with one warning.
     *
     * @return whether the run goes on with the next publication
     */
    private boolean abandonSettled(TargetEventPublication publication) {
        UUID id = publication.getIdentifier();
        boolean conflicted = false;
        try {
            if (publications.markAbandoned(id, publication.getStatus())) {
                logAbandoned(publication);
                return true;
            }
        } catch (RuntimeException e) {
            if (!SerializationFailures.isSerializationFailure(e)) {
                reportUnmarked(publication, e);
                return true;
            }
            conflicted = true;
        }
        if (reportedAbandoned.contains(id)) {
            return true;
        }
        Optional<Status> current = publications.pendingStatus(id);
        if (current.filter(EventPublicationRepository.STALEABLE::contains).isPresent()) {
            LOG.debugf("Outbox publication %s is given up on but another instance is sending it", id);
            return false;
        }
        if (current.isEmpty() || conflicted) {
            LOG.debugf("Outbox publication %s was changed by another instance", id);
        } else {
            reportUnmarked(publication, null);
        }
        return true;
    }

    /**
     * A publication this run took over is left failed when it cannot be marked abandoned, so that it does not look
     * claimed.
     */
    private void abandonTakenOver(TargetEventPublication publication) {
        UUID id = publication.getIdentifier();
        RuntimeException failure = null;
        try {
            if (publications.markAbandoned(id, Status.RESUBMITTED)) {
                logAbandoned(publication);
                return;
            }
        } catch (RuntimeException e) {
            failure = e;
        }
        reportUnmarked(publication, failure);
        publications.markFailed(id);
    }

    private void reportUnmarked(TargetEventPublication publication, RuntimeException failure) {
        if (reportedAbandoned.add(publication.getIdentifier())) {
            LOG.warnf(failure, "Skipping outbox publication %s of type %s after %d attempt(s): an abandon policy or the"
                    + " abandon-after-attempts limit gave up on it, and it could not be marked abandoned. Delete it"
                    + " through AbandonedEventPublications", publication.getIdentifier(),
                    EventTypes.printable(publication.getEventType()),
                    publication.getCompletionAttempts());
        }
    }

    private static void logAbandoned(TargetEventPublication publication) {
        LOG.warnf("Abandoned outbox publication %s of type %s after %d attempt(s)", publication.getIdentifier(),
                EventTypes.printable(publication.getEventType()), publication.getCompletionAttempts());
    }

    /**
     * A serialization failure (SQLState {@code 40001}) means another instance claimed the publication concurrently.
     * Caught here, around the claim's own transaction, so that a failure reported at commit counts too.
     */
    private static boolean claimed(UUID id, BooleanSupplier claim) {
        try {
            return claim.getAsBoolean();
        } catch (RuntimeException e) {
            if (SerializationFailures.isSerializationFailure(e)) {
                LOG.debugf("Outbox publication %s was claimed concurrently", id);
                return false;
            }
            throw e;
        }
    }

    private Optional<Object> read(TargetEventPublication publication) {
        try {
            return Optional.ofNullable(publication.getEvent());
        } catch (RuntimeException e) {
            logFailure(publication.getIdentifier(), EventTypes.printable(publication.getEventType()), e);
            return Optional.empty();
        }
    }

    /**
     * Sends one claimed publication and records the outcome. A send that times out is cancelled, so that a late
     * acknowledgement is not reported as externalized.
     *
     * @return whether the broker acknowledged it
     */
    boolean send(UUID publicationId, Object event) {
        publications.markProcessing(publicationId);
        String eventType = event.getClass().getName();
        CompletableFuture<?> sent = externalizer.externalize(event);
        try {
            sent.get(config.outbox().sendTimeout().toMillis(), TimeUnit.MILLISECONDS);
            publications.markCompleted(publicationId);
            return true;
        } catch (InterruptedException e) {
            try {
                publications.markFailed(publicationId);
            } finally {
                Thread.currentThread().interrupt();
            }
            return false;
        } catch (TimeoutException e) {
            sent.cancel(true);
            logFailure(publicationId, eventType, e);
        } catch (ExecutionException e) {
            logFailure(publicationId, eventType, Failures.unwrap(e));
        } catch (RuntimeException e) {
            logFailure(publicationId, eventType, e);
        }
        publications.markFailed(publicationId);
        return false;
    }

    /**
     * Logs a failed send at ERROR once per publication, and at DEBUG when the same publication fails again on the
     * following runs, so that a broker outage does not flood the log.
     */
    void logFailure(UUID publicationId, String eventType, Throwable failure) {
        if (publicationId.equals(lastFailure)) {
            LOG.debugf(failure, "Externalizing publication %s failed again", publicationId);
        } else {
            lastFailure = publicationId;
            LOG.errorf(failure, "Could not externalize an event of type %s (publication %s), retrying on the next"
                    + " runs", eventType, publicationId);
        }
    }

    /**
     * Fails the startup on outbox settings every run would fail on, naming the property.
     */
    static void validate(ExternalizationRuntimeConfig.Outbox outbox) {
        requirePositive("interval", outbox.interval());
        requirePositive("send-timeout", outbox.sendTimeout());
        if (outbox.staleAfter().isNegative()) {
            throw invalid("stale-after", "must not be negative", outbox.staleAfter());
        }
        if (outbox.batchSize() < 1) {
            throw invalid("batch-size", "must be at least 1", outbox.batchSize());
        }
    }

    private static void requirePositive(String property, Duration value) {
        if (value.isNegative() || value.isZero()) {
            throw invalid(property, "must be positive", value);
        }
    }

    private static IllegalArgumentException invalid(String property, String rule, Object value) {
        return new IllegalArgumentException(
                "quarkus.modulith.events.externalization.outbox." + property + " " + rule + ", got " + value);
    }
}
