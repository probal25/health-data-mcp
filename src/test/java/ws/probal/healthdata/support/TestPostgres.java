package ws.probal.healthdata.support;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

/** A PostgreSQL 18 container initialised with the same role script as Docker Compose. */
public final class TestPostgres {

    public static final String ADMIN = "healthdata_admin";
    public static final String OWNER = "healthdata_owner";
    public static final String LOADER = "healthdata_loader";
    public static final String APP = "healthdata_app";

    private TestPostgres() {
    }

    public static PostgreSQLContainer create() {
        return new PostgreSQLContainer("postgres:18")
                .withDatabaseName("healthdata")
                .withUsername(ADMIN)
                .withPassword(password(ADMIN))
                .withEnv("DB_OWNER_PASSWORD", password(OWNER))
                .withEnv("DB_LOADER_PASSWORD", password(LOADER))
                .withEnv("DB_APP_PASSWORD", password(APP))
                .withCopyFileToContainer(
                        MountableFile.forHostPath("docker/initdb/01-roles.sql"),
                        "/docker-entrypoint-initdb.d/01-roles.sql");
    }

    /** Throwaway passwords that exist only inside test containers. */
    public static String password(String role) {
        return "test-only-" + role;
    }

    public static Connection connect(PostgreSQLContainer postgres, String role) throws SQLException {
        return DriverManager.getConnection(postgres.getJdbcUrl(), role, password(role));
    }
}
