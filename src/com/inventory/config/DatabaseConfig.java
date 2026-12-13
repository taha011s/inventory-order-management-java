package com.inventory.config;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

public final class DatabaseConfig {
    private DatabaseConfig() {}

    public static Connection getConnection() throws SQLException {
        Properties settings = new Properties();
        Path path = Path.of("db.properties");
        if (Files.exists(path) && (System.getenv("DB_URL") == null
                || System.getenv("DB_USER") == null || System.getenv("DB_PASSWORD") == null)) {
            try (Reader reader = Files.newBufferedReader(path)) {
                settings.load(reader);
            } catch (IOException e) {
                throw new SQLException("Cannot read db.properties", e);
            }
        }

        String url = setting(settings, "DB_URL", "db.url");
        String user = setting(settings, "DB_USER", "db.user");
        String password = setting(settings, "DB_PASSWORD", "db.password");
        return DriverManager.getConnection(url, user, password);
    }

    private static String setting(Properties settings, String variable, String key) throws SQLException {
        String value = System.getenv(variable);
        if (value == null) {
            value = settings.getProperty(key);
        }
        if (value == null || (value.isBlank() && !key.equals("db.password"))) {
            throw new SQLException("Set " + variable + " or configure " + key + " in db.properties");
        }
        return value;
    }
}
