package com.lendloop.database;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.concurrent.BlockingDeque;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * A deliberately small connection pool.
 *
 * <p>Opening a MySQL connection (TCP + TLS handshake + authentication) takes far longer
 * than running a typical query, so idle connections are kept and reused. Callers receive
 * a proxy whose {@code close()} returns the real connection to the pool instead of
 * closing it, which means normal try-with-resources code works unchanged.</p>
 */
final class ConnectionPool {

    private static final int MAX_IDLE = 6;

    private final DatabaseConfig config;
    private final BlockingDeque<Connection> idle = new LinkedBlockingDeque<>();

    ConnectionPool(DatabaseConfig config) {
        this.config = config;
    }

    Connection borrow() throws SQLException {
        Connection raw;
        while ((raw = idle.pollFirst()) != null) {
            if (isUsable(raw)) {
                return wrap(raw);
            }
            closeQuietly(raw);
        }
        return wrap(DriverManager.getConnection(config.jdbcUrl(true), config.getUser(), config.getPassword()));
    }

    private boolean isUsable(Connection connection) {
        try {
            return !connection.isClosed() && connection.isValid(2);
        } catch (SQLException e) {
            return false;
        }
    }

    private Connection wrap(Connection raw) {
        AtomicBoolean closed = new AtomicBoolean(false);
        return (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "close":
                            if (closed.compareAndSet(false, true)) {
                                release(raw);
                            }
                            return null;
                        case "isClosed":
                            return closed.get() || raw.isClosed();
                        case "unwrap":
                            return raw.unwrap((Class<?>) args[0]);
                        default:
                            if (closed.get()) {
                                throw new SQLException("Connection already returned to the pool");
                            }
                            try {
                                return method.invoke(raw, args);
                            } catch (InvocationTargetException e) {
                                throw e.getCause();
                            }
                    }
                });
    }

    /** Resets the connection to a clean state and keeps it for reuse. */
    private void release(Connection raw) {
        try {
            if (!raw.getAutoCommit()) {
                raw.rollback();
                raw.setAutoCommit(true);
            }
            raw.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            if (idle.size() < MAX_IDLE) {
                idle.offerFirst(raw);
            } else {
                raw.close();
            }
        } catch (SQLException e) {
            closeQuietly(raw);
        }
    }

    void shutdown() {
        Connection c;
        while ((c = idle.pollFirst()) != null) {
            closeQuietly(c);
        }
    }

    private static void closeQuietly(Connection connection) {
        try {
            connection.close();
        } catch (SQLException ignored) {
            // nothing useful to do
        }
    }
}
