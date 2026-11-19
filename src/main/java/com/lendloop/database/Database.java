package com.lendloop.database;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * Central access point for database connections and transactions.
 *
 * <pre>
 * Database.inTransaction(conn -&gt; {
 *     // several DAO calls that must succeed or fail together
 *     return result;
 * });
 * </pre>
 */
public final class Database {

    /** Outcome of the start-up connectivity check. */
    public enum Status {
        OK, SERVER_UNREACHABLE, ACCESS_DENIED, DATABASE_MISSING, SCHEMA_MISSING
    }

    /** Work executed inside a database transaction. */
    @FunctionalInterface
    public interface TransactionWork<T> {
        T execute(Connection connection) throws SQLException;
    }

    private static volatile DatabaseConfig config;
    private static volatile ConnectionPool pool;

    private Database() {
    }

    public static synchronized void configure(DatabaseConfig newConfig) {
        if (pool != null) {
            pool.shutdown();
        }
        config = newConfig;
        pool = new ConnectionPool(newConfig);
    }

    public static DatabaseConfig getConfig() {
        ensureConfigured();
        return config;
    }

    /** Borrows a pooled connection. Always use it in try-with-resources. */
    public static Connection getConnection() throws SQLException {
        ensureConfigured();
        return pool.borrow();
    }

    /**
     * Runs the work in a single transaction: commit on success, rollback on any exception.
     * READ COMMITTED isolation plus explicit {@code SELECT ... FOR UPDATE} row locks in the
     * DAOs is what prevents two people from booking the same item at the same time.
     */
    public static <T> T inTransaction(TransactionWork<T> work) {
        final int maxAttempts = 3;
        for (int attempt = 1; ; attempt++) {
            try (Connection connection = getConnection()) {
                connection.setAutoCommit(false);
                connection.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
                try {
                    T result = work.execute(connection);
                    connection.commit();
                    return result;
                } catch (SQLException e) {
                    rollbackQuietly(connection);
                    // MySQL picked this transaction as a deadlock victim: everything was rolled
                    // back, so it is safe to simply run the whole unit of work again.
                    if (isRetryable(e) && attempt < maxAttempts) {
                        backOff(attempt);
                        continue;
                    }
                    throw new DataAccessException("The database operation failed and was rolled back.", e);
                } catch (RuntimeException e) {
                    rollbackQuietly(connection);
                    throw e;
                }
            } catch (SQLException e) {
                throw new DataAccessException("Could not connect to the database.", e);
            }
        }
    }

    private static boolean isRetryable(SQLException e) {
        return e.getErrorCode() == 1213 || e.getErrorCode() == 1205;
    }

    private static void backOff(int attempt) {
        try {
            Thread.sleep(40L * attempt + (long) (Math.random() * 40));
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
    }

    private static void rollbackQuietly(Connection connection) {
        try {
            connection.rollback();
        } catch (SQLException ignored) {
            // the original exception is more important
        }
    }

    /** Checks that MySQL is reachable and that the LendLoop schema exists. */
    public static Status checkStatus() {
        ensureConfigured();
        try (Connection connection = getConnection();
             PreparedStatement ps = connection.prepareStatement(
                     "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name IN ('users','items','transactions')")) {
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1) == 3 ? Status.OK : Status.SCHEMA_MISSING;
            }
        } catch (SQLException e) {
            return classify(e);
        }
    }

    static Status classify(SQLException e) {
        int code = e.getErrorCode();
        if (code == 1049) {
            return Status.DATABASE_MISSING;
        }
        if (code == 1045 || code == 1044) {
            return Status.ACCESS_DENIED;
        }
        return Status.SERVER_UNREACHABLE;
    }

    /** Connection to the server without selecting a database (used to create it). */
    static Connection openServerConnection() throws SQLException {
        ensureConfigured();
        return DriverManager.getConnection(config.jdbcUrl(false), config.getUser(), config.getPassword());
    }

    public static synchronized void shutdown() {
        if (pool != null) {
            pool.shutdown();
        }
    }

    private static void ensureConfigured() {
        if (config == null) {
            configure(DatabaseConfig.load());
        }
    }
}
