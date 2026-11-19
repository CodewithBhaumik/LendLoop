package com.lendloop.database;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Runs the bundled {@code lendloop.sql} script. Used on first launch when the database
 * does not exist yet, and by the integration tests to build a throw-away test database.
 */
public final class DatabaseInstaller {

    private static final String SCRIPT = "/sql/lendloop.sql";

    private DatabaseInstaller() {
    }

    /** Creates the configured database from the bundled script (drops it first if present). */
    public static void installDefault() {
        installInto(Database.getConfig().getDatabase());
    }

    /** Creates (or re-creates) a database with the given name from the bundled script. */
    public static void installInto(String databaseName) {
        if (!databaseName.matches("[A-Za-z0-9_]+")) {
            throw new IllegalArgumentException("Invalid database name");
        }
        try (Connection connection = Database.openServerConnection()) {
            run(connection, loadScript(), databaseName);
        } catch (SQLException e) {
            throw new DataAccessException("Creating the database failed: " + e.getMessage(), e);
        }
    }

    /**
     * Creates an empty database from the bundled schema and then runs {@code fixtureScript}
     * (plain INSERT statements) in it. Used by the automated tests.
     */
    public static void installSchemaInto(String databaseName, String fixtureScript) {
        if (!databaseName.matches("[A-Za-z0-9_]+")) {
            throw new IllegalArgumentException("Invalid database name");
        }
        try (Connection connection = Database.openServerConnection()) {
            run(connection, loadResource("/sql/schema.sql"), databaseName);
            if (fixtureScript != null) {
                try (Statement statement = connection.createStatement()) {
                    statement.execute("USE " + databaseName);
                }
                run(connection, fixtureScript, databaseName);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Creating the database failed: " + e.getMessage(), e);
        }
    }

    /** Executes the script on the given server connection, renaming the database to {@code targetDatabase}. */
    public static void run(Connection connection, String script, String targetDatabase) throws SQLException {
        String sql = script
                .replace("DROP DATABASE IF EXISTS lendloop;", "DROP DATABASE IF EXISTS " + targetDatabase + ";")
                .replace("CREATE DATABASE lendloop ", "CREATE DATABASE " + targetDatabase + " ")
                .replace("USE lendloop;", "USE " + targetDatabase + ";");
        try (Statement statement = connection.createStatement()) {
            for (String part : split(sql)) {
                statement.execute(part);
            }
        }
    }

    public static String loadScript() {
        return loadResource(SCRIPT);
    }

    static String loadResource(String path) {
        try (InputStream in = DatabaseInstaller.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new DataAccessException("The database script is missing from the application bundle.");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new DataAccessException("Could not read the database script.", e);
        }
    }

    /**
     * Splits the script into statements. Comment lines are dropped and a statement ends
     * with a semicolon at the end of a line, so semicolons inside text values are safe.
     */
    static List<String> split(String script) {
        List<String> statements = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String line : script.split("\\R")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("--")) {
                continue;
            }
            current.append(line).append('\n');
            if (trimmed.endsWith(";")) {
                String statement = current.toString().trim();
                statements.add(statement.substring(0, statement.length() - 1));
                current.setLength(0);
            }
        }
        if (!current.toString().isBlank()) {
            statements.add(current.toString().trim());
        }
        return statements;
    }
}
