package io.quarkiverse.modulith.events.core;

import java.time.Instant;
import java.util.Arrays;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jboss.logging.Logger;

import io.quarkiverse.modulith.events.EventPublication.Status;

/**
 * Reads the status a store keeps as text, for stores that share their table with other versions of Quarkus Modulith
 * or with Spring Modulith.
 * <p>
 * A publication without status, written by Spring Modulith 1.x, is {@code COMPLETED} when it has a completion date
 * and {@code FAILED} otherwise. A status this version does not know, written by a newer version, reads the same way
 * and is reported once per value with a warning, so that one such row never fails the read of a whole page. The
 * conditions the stores evaluate in the database compare the stored text, so they never match an unknown status: the
 * registry does not claim, resubmit, mark stale or abandon such a publication. It still shows among the incomplete
 * publications while it has no completion date. With a completion date it is not incomplete, and it is completed only
 * for the stores that take every dated publication that is not abandoned as completed (MongoDB and Neo4j).
 * <p>
 * Each store keeps one instance, which remembers the values it reported.
 */
public final class StoredStatus {

    static final int MAX_REPORTED = 16;
    static final int MAX_LOGGED_LENGTH = 32;
    private static final Logger LOG = Logger.getLogger(StoredStatus.class);
    private static final Map<String, Status> KNOWN = Arrays.stream(Status.values())
            .collect(Collectors.toUnmodifiableMap(Status::name, Function.identity()));

    final Set<String> reported = ConcurrentHashMap.newKeySet();

    /**
     * @param stored the stored status, {@code null} for a publication without status
     * @param completionDate the completion date of the publication
     * @return the status of the publication
     */
    public Status read(String stored, Optional<Instant> completionDate) {
        if (Objects.isNull(stored)) {
            return derived(completionDate);
        }
        Status known = KNOWN.get(stored);
        if (Objects.nonNull(known)) {
            return known;
        }
        Status derived = derived(completionDate);
        if (reported.size() < MAX_REPORTED && reported.add(stored)) {
            LOG.warnf("An event publication has the status '%s', which this version does not know: a newer version"
                    + " probably shares the table. Such publications read as %s and are never resubmitted or abandoned"
                    + " by this version", printable(stored), derived);
        }
        return derived;
    }

    private static Status derived(Optional<Instant> completionDate) {
        return completionDate.isPresent() ? Status.COMPLETED : Status.FAILED;
    }

    /**
     * @return the value without anything that could forge a log line, shortened
     */
    static String printable(String stored) {
        String shortened = stored.length() > MAX_LOGGED_LENGTH ? stored.substring(0, MAX_LOGGED_LENGTH) : stored;
        return shortened.replaceAll("[^A-Za-z0-9_-]", "?");
    }
}
