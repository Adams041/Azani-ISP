package ke.azani.isp.config;

import java.util.Objects;

/**
 * MySQL connection settings. Environment variables take precedence over defaults.
 */
public record DatabaseConfig(String url, String username, String password) {
    public DatabaseConfig {
        Objects.requireNonNull(url, "Database URL is required");
        Objects.requireNonNull(username, "Database username is required");
        Objects.requireNonNull(password, "Database password is required");
    }

    public static DatabaseConfig fromEnvironment() {
        return new DatabaseConfig(
                setting("AZANI_DB_URL", "jdbc:mysql://localhost:3306/azani_isp"),
                setting("AZANI_DB_USER", "root"),
                setting("AZANI_DB_PASSWORD", ""));
    }

    private static String setting(String name, String fallback) {
        String value = System.getenv(name);
        return value == null ? fallback : value;
    }
}
