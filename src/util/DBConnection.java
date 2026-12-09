package util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * Provides JDBC database connections to the MySQL {@code bank_db} database.
 * Reads credentials from environment variables ({@code DB_USER}, {@code DB_PASSWORD})
 * with local development fallbacks so secrets are not hardcoded blindly.
 */
public final class DBConnection {

    private static final String DEFAULT_URL = "jdbc:mysql://localhost:3306/bank_db";
    private static final String DEFAULT_USER = "root";
    private static final String DEFAULT_PASSWORD = "password";

    private DBConnection() {
        // Prevent instantiation of utility class
    }

    /**
     * Opens and returns a new {@link Connection} to {@code bank_db}.
     *
     * @return active JDBC connection
     * @throws SQLException if a database access error occurs or the driver is missing
     */
    public static Connection getConnection() throws SQLException {
        String url = getEnvOrDefault("DB_URL", DEFAULT_URL);
        String user = getEnvOrDefault("DB_USER", DEFAULT_USER);
        String envPassword = System.getenv("DB_PASSWORD");
        String password = (envPassword != null) ? envPassword : DEFAULT_PASSWORD;
        return DriverManager.getConnection(url, user, password);
    }

    private static String getEnvOrDefault(String key, String defaultValue) {
        String value = System.getenv(key);
        return (value != null && !value.trim().isEmpty()) ? value.trim() : defaultValue;
    }
}
