package com.lendloop.database;

import java.sql.SQLException;

/**
 * Unchecked wrapper for database failures so that services and views are not
 * cluttered with SQLException handling. The original exception is kept as the cause.
 */
public class DataAccessException extends RuntimeException {

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }

    public DataAccessException(String message) {
        super(message);
    }

    /** True when MySQL rejected the statement because of a UNIQUE constraint (error 1062). */
    public boolean isDuplicateKey() {
        Throwable cause = getCause();
        return cause instanceof SQLException && ((SQLException) cause).getErrorCode() == 1062;
    }
}
