package com.lendloop.database;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Database connection settings.
 *
 * <p>Settings are read from {@code config/db.properties} (next to the project or the jar),
 * or from {@code ~/.lendloop/db.properties}. The file location can also be forced with
 * {@code -Dlendloop.config=path}. Credentials stay in that local file and are never shown
 * in the user interface.</p>
 */
public final class DatabaseConfig {

    private final String host;
    private final int port;
    private final String database;
    private final String user;
    private final String password;
    private final Path source;

    public DatabaseConfig(String host, int port, String database, String user, String password, Path source) {
        this.host = host;
        this.port = port;
        this.database = database;
        this.user = user;
        this.password = password;
        this.source = source;
    }

    /** Loads the configuration using the lookup order described in the class comment. */
    public static DatabaseConfig load() {
        Properties props = new Properties();
        try (InputStream in = DatabaseConfig.class.getResourceAsStream("/config/db.default.properties")) {
            if (in != null) {
                props.load(in);
            }
        } catch (IOException ignored) {
            // defaults are optional
        }

        Path file = locateConfigFile();
        if (file != null) {
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                props.load(reader);
            } catch (IOException e) {
                throw new DataAccessException("Could not read the database configuration file.", e);
            }
        }

        return new DatabaseConfig(
                props.getProperty("db.host", "localhost").trim(),
                parsePort(props.getProperty("db.port", "3306")),
                props.getProperty("db.name", "lendloop").trim(),
                props.getProperty("db.user", "root").trim(),
                props.getProperty("db.password", ""),
                file);
    }

    private static int parsePort(String value) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return 3306;
        }
    }

    private static Path locateConfigFile() {
        List<Path> candidates = new ArrayList<>();
        String forced = System.getProperty("lendloop.config");
        if (forced != null && !forced.isBlank()) {
            candidates.add(Paths.get(forced));
        }
        candidates.add(Paths.get("config", "db.properties"));
        Path appDir = applicationDirectory();
        if (appDir != null) {
            candidates.add(appDir.resolve("config").resolve("db.properties"));
            if (appDir.getParent() != null) {
                candidates.add(appDir.getParent().resolve("config").resolve("db.properties"));
            }
        }
        candidates.add(Paths.get(System.getProperty("user.home"), ".lendloop", "db.properties"));

        for (Path candidate : candidates) {
            if (Files.isRegularFile(candidate)) {
                return candidate.toAbsolutePath();
            }
        }
        return null;
    }

    /** Folder that contains the running jar (or the classes folder during development). */
    private static Path applicationDirectory() {
        try {
            Path location = Paths.get(DatabaseConfig.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            return Files.isDirectory(location) ? location.getParent() : location.getParent();
        } catch (URISyntaxException | SecurityException | NullPointerException e) {
            return null;
        }
    }

    /** Same server and credentials, different database (used by the integration tests). */
    public DatabaseConfig withDatabase(String otherDatabase) {
        return new DatabaseConfig(host, port, otherDatabase, user, password, source);
    }

    /** JDBC URL, with or without the database name (without is used to create the database). */
    public String jdbcUrl(boolean includeDatabase) {
        return "jdbc:mysql://" + host + ":" + port + "/" + (includeDatabase ? database : "")
                + "?sslMode=PREFERRED&allowPublicKeyRetrieval=true&characterEncoding=UTF-8"
                + "&connectTimeout=5000&socketTimeout=30000&useUnicode=true";
    }

    public String getHost() {
        return host;
    }

    public int getPort() {
        return port;
    }

    public String getDatabase() {
        return database;
    }

    String getUser() {
        return user;
    }

    String getPassword() {
        return password;
    }

    /** Where the settings came from, or null when only defaults were used. */
    public Path getSource() {
        return source;
    }

    /** Safe description for messages: never includes the user name or password. */
    public String describe() {
        return database + " on " + host + ":" + port;
    }
}
