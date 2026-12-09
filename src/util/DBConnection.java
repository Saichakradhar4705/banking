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

    private static final String DRIVER_CLASS = "com.mysql.cj.jdbc.Driver";
    private static final String DEFAULT_URL = "jdbc:mysql://localhost:3306/bank_db";
    private static final String DEFAULT_USER = "root";
    private static final String DEFAULT_PASSWORD = "password";

    private DBConnection() {
        // Prevent instantiation of utility class
    }

    /**
     * Loads the MySQL Connector/J driver and opens a {@link Connection} to {@code bank_db}.
     * Reads {@code DB_USER} and {@code DB_PASSWORD} (plus optional {@code DB_URL}) from
     * environment variables, falling back to {@code root} / {@code password} for local use.
     *
     * @return active JDBC connection
     * @throws SQLException if the JDBC driver is missing or database connection fails
     */
    public static Connection getConnection() throws SQLException {
        try {
            Class.forName(DRIVER_CLASS);
        } catch (ClassNotFoundException e) {
            throw new SQLException(
                    "MySQL JDBC Driver (" + DRIVER_CLASS + ") not found on classpath.", e);
        }

        String url = getEnvOrDefault("DB_URL", DEFAULT_URL);
        String user = getEnvOrDefault("DB_USER", DEFAULT_USER);
        // Allow explicit empty string password via DB_PASSWORD="" while defaulting when unset
        String envPassword = System.getenv("DB_PASSWORD");
        String password = (envPassword != null) ? envPassword : DEFAULT_PASSWORD;
        return DriverManager.getConnection(url, user, password);
    }

    private static String getEnvOrDefault(String key, String defaultValue) {
        String value = System.getenv(key);
        return (value != null && !value.trim().isEmpty()) ? value.trim() : defaultValue;
    }
}
