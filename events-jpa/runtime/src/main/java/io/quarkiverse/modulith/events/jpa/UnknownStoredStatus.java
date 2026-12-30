package io.quarkiverse.modulith.events.jpa;

import java.util.Objects;

import io.quarkiverse.modulith.events.EventPublication.Status;

/**
 * Explains the failure of a read that met a status this version does not know. The status column is mapped to the
 * enum, so Hibernate ORM cannot read such a row and fails with the enum's own message, which names neither the table
 * nor what to do.
 */
final class UnknownStoredStatus {

    static final String MESSAGE = "An event publication has a status this version does not know: a newer version of"
            + " Quarkus Modulith or Spring Modulith shares the event publication tables. Run this application with that"
            + " version, or give the publication a status this version knows";
    private static final String NO_CONSTANT = "No enum constant " + Status.class.getCanonicalName() + ".";
    private static final int MAX_DEPTH = 8;

    private UnknownStoredStatus() {
    }

    /**
     * @return an exception that says what happened when the failure comes from an unknown status, the failure itself
     *         otherwise
     */
    static RuntimeException explain(RuntimeException failure) {
        Throwable cause = failure;
        for (int depth = 0; depth < MAX_DEPTH && Objects.nonNull(cause); depth++) {
            if (cause instanceof IllegalArgumentException && Objects.nonNull(cause.getMessage())
                    && cause.getMessage().startsWith(NO_CONSTANT)) {
                return new IllegalStateException(MESSAGE, failure);
            }
            cause = cause.getCause();
        }
        return failure;
    }
}
