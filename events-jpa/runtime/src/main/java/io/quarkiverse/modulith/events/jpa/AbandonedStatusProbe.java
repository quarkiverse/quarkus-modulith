package io.quarkiverse.modulith.events.jpa;

import java.util.Objects;
import java.util.Set;

import org.hibernate.JDBCException;
import org.jboss.logging.Logger;

/**
 * Finds out, once, what the table of terminal publications does with the status {@code ABANDONED}. A table Hibernate
 * ORM created for a version before 2.2.0 limits the column to the five statuses of that version, with a check
 * constraint or a native enum type depending on the database, and Hibernate ORM never alters either. On such a table
 * writing the status fails, and on H2 even comparing the column with it does.
 * <p>
 * Two questions, because a read must never write: the metrics gauge counts abandoned publications on the scrape
 * thread, possibly with a database user that may only read.
 * <ul>
 * <li>{@link #accepted Writing}: a row with the status is inserted and read back in a transaction that is rolled
 * back, so nothing is stored and the caller's transaction is never the one that fails. Reading it back catches a
 * MySQL or MariaDB outside strict mode, which stores a value its native enum does not have as an empty string
 * without failing.</li>
 * <li>{@link #comparable Reading}: one query compares the column with the status, in a transaction of its own.</li>
 * </ul>
 * A rejection is remembered and logged once, with what to do: the store then records and finds no abandoned
 * publications, as before 2.2.0, until the column is widened and the application restarted.
 */
final class AbandonedStatusProbe {

    private static final Logger LOG = Logger.getLogger(AbandonedStatusProbe.class);
    private static final String DATA_EXCEPTION = "22";
    private static final Set<String> REJECTIONS = Set.of("23514", "23513", "23000", "01000");

    private volatile Boolean accepted;
    private volatile boolean compared;

    /**
     * @param insert inserts a row with status {@code ABANDONED} into the table in a transaction of its own, reads it
     *        back and throws {@link RolledBack} with what it found, which rolls that transaction back
     * @param table the table name, for the warning
     * @return whether the table stores the status
     * @throws JDBCException if the insert failed for another reason than the value, a lost connection for example,
     *         which says nothing about the table: the next call asks again
     */
    boolean accepted(Runnable insert, String table) {
        Boolean known = accepted;
        if (Objects.nonNull(known)) {
            return known;
        }
        try {
            insert.run();
            throw new IllegalStateException("The row that asks the table " + table + " was not rolled back");
        } catch (RolledBack answer) {
            if (answer.stored == 1) {
                accepted = true;
                return true;
            }
            return rejected(table, "it stored another value");
        } catch (JDBCException e) {
            if (!isRejection(e.getSQLState())) {
                throw e;
            }
            return rejected(table, "SQL state " + e.getSQLState());
        }
    }

    /**
     * Never writes.
     *
     * @param compare runs a query that compares the status column with {@code ABANDONED}, in a transaction of its
     *        own
     * @param table the table name, for the warning
     * @return whether queries about abandoned publications can run on the table; {@code false} too once the table is
     *         known to reject the status, which therefore has none
     * @throws JDBCException if the query failed for another reason than the value: the next call asks again
     */
    boolean comparable(Runnable compare, String table) {
        Boolean known = accepted;
        if (Objects.nonNull(known)) {
            return known;
        }
        if (compared) {
            return true;
        }
        try {
            compare.run();
            compared = true;
            return true;
        } catch (JDBCException e) {
            if (!isRejection(e.getSQLState())) {
                throw e;
            }
            return rejected(table, "SQL state " + e.getSQLState());
        }
    }

    private boolean rejected(String table, String evidence) {
        accepted = false;
        LOG.warnf("The table %s rejects the status ABANDONED (%s). Hibernate ORM created its status column for an"
                + " earlier version and does not alter it, so abandoned publications keep the status FAILED, as before"
                + " 2.2.0. Widen the column as the event stores guide describes in \"Upgrading tables created before"
                + " 2.2.0\", then restart", table, evidence);
        return false;
    }

    /**
     * Ends the transaction of the insert without storing its row, and says whether the row read back as abandoned. It
     * carries no stack trace: it is thrown and caught within one call.
     */
    static final class RolledBack extends RuntimeException {

        private static final long serialVersionUID = 1L;

        private final long stored;

        /**
         * @param stored how many rows with the inserted identifier have the status
         */
        RolledBack(long stored) {
            super("the row that asks the table is rolled back", null, false, false);
            this.stored = stored;
        }
    }

    /**
     * @return whether the SQL state says that the database refused the value: a data exception (class 22, the native
     *         enum of H2), a check constraint violation (23514 on PostgreSQL, 23513 on H2, the unspecific 23000 of
     *         Oracle, SQL Server and MariaDB), or the truncation MySQL and MariaDB report for a value outside a native
     *         enum (01000). Other violations say nothing about the status. Oracle, SQL Server, MySQL and MariaDB
     *         report those of a key or a not-null column as 23000 too: the insert fills every column of the mapping
     *         with a fresh identifier, so only a column added to the table by hand can cause one
     */
    static boolean isRejection(String sqlState) {
        return Objects.nonNull(sqlState) && (sqlState.startsWith(DATA_EXCEPTION) || REJECTIONS.contains(sqlState));
    }
}
