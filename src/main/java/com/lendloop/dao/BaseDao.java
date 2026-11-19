package com.lendloop.dao;

import com.lendloop.database.DataAccessException;
import com.lendloop.database.Database;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Shared JDBC plumbing for all DAOs.
 *
 * <p>Every query goes through a {@link PreparedStatement} with bound parameters, so user
 * input is never concatenated into SQL (prevents SQL injection). Each helper exists in two
 * forms: one that opens its own pooled connection, and one that uses a connection supplied
 * by a service that is running a multi-step database transaction.</p>
 */
public abstract class BaseDao {

    /** Converts the current row of a ResultSet into an object. */
    @FunctionalInterface
    protected interface RowMapper<T> {
        T map(ResultSet rs) throws SQLException;
    }

    protected <T> List<T> query(String sql, RowMapper<T> mapper, Object... params) {
        try (Connection connection = Database.getConnection()) {
            return query(connection, sql, mapper, params);
        } catch (SQLException e) {
            throw wrap(e);
        }
    }

    protected <T> List<T> query(Connection connection, String sql, RowMapper<T> mapper, Object... params) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                List<T> rows = new ArrayList<>();
                while (rs.next()) {
                    rows.add(mapper.map(rs));
                }
                return rows;
            }
        }
    }

    protected <T> Optional<T> queryOne(String sql, RowMapper<T> mapper, Object... params) {
        List<T> rows = query(sql, mapper, params);
        return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));
    }

    protected <T> Optional<T> queryOne(Connection connection, String sql, RowMapper<T> mapper, Object... params) throws SQLException {
        List<T> rows = query(connection, sql, mapper, params);
        return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));
    }

    /** Runs a query whose first column is a number (COUNT, MAX ...). Returns 0 for no rows / NULL. */
    protected int queryInt(String sql, Object... params) {
        return queryOne(sql, rs -> rs.getInt(1), params).orElse(0);
    }

    protected int queryInt(Connection connection, String sql, Object... params) throws SQLException {
        return queryOne(connection, sql, rs -> rs.getInt(1), params).orElse(0);
    }

    protected int update(String sql, Object... params) {
        try (Connection connection = Database.getConnection()) {
            return update(connection, sql, params);
        } catch (SQLException e) {
            throw wrap(e);
        }
    }

    protected int update(Connection connection, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            bind(ps, params);
            return ps.executeUpdate();
        }
    }

    /** Executes an INSERT and returns the AUTO_INCREMENT key MySQL generated. */
    protected int insert(String sql, Object... params) {
        try (Connection connection = Database.getConnection()) {
            return insert(connection, sql, params);
        } catch (SQLException e) {
            throw wrap(e);
        }
    }

    protected int insert(Connection connection, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(ps, params);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : 0;
            }
        }
    }

    private static void bind(PreparedStatement ps, Object... params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            Object value = params[i];
            int index = i + 1;
            if (value == null) {
                ps.setNull(index, Types.NULL);
            } else if (value instanceof Enum<?>) {
                ps.setString(index, ((Enum<?>) value).name());
            } else if (value instanceof LocalDate || value instanceof LocalDateTime) {
                ps.setObject(index, value);
            } else if (value instanceof Boolean) {
                ps.setBoolean(index, (Boolean) value);
            } else {
                ps.setObject(index, value);
            }
        }
    }

    // ---- ResultSet helpers -------------------------------------------------------------

    protected static LocalDate date(ResultSet rs, String column) throws SQLException {
        return rs.getObject(column, LocalDate.class);
    }

    protected static LocalDateTime dateTime(ResultSet rs, String column) throws SQLException {
        return rs.getObject(column, LocalDateTime.class);
    }

    /** Money column; never null (0.00 when the column is NULL). */
    protected static BigDecimal money(ResultSet rs, String column) throws SQLException {
        BigDecimal value = rs.getBigDecimal(column);
        return value == null ? BigDecimal.ZERO.setScale(2) : value;
    }

    /** Money column that may legitimately be NULL (e.g. no weekly rate). */
    protected static BigDecimal nullableMoney(ResultSet rs, String column) throws SQLException {
        return rs.getBigDecimal(column);
    }

    protected static Integer nullableInt(ResultSet rs, String column) throws SQLException {
        int value = rs.getInt(column);
        return rs.wasNull() ? null : value;
    }

    protected static <E extends Enum<E>> E enumOf(Class<E> type, String value) {
        return value == null ? null : Enum.valueOf(type, value);
    }

    /** Escapes LIKE wildcards in user input and wraps it as a "contains" pattern. */
    protected static String likePattern(String text) {
        String escaped = text.trim()
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }

    protected static DataAccessException wrap(SQLException e) {
        return new DataAccessException("Database error: " + e.getMessage(), e);
    }
}
