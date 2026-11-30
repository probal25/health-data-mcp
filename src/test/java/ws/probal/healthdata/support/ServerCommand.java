package ws.probal.healthdata.support;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import ws.probal.healthdata.HealthDataMcpApplication;

/** How to run the real application in the {@code stdio} profile as a separate process. */
public final class ServerCommand {

    private ServerCommand() {
    }

    public static String java() {
        return Path.of(System.getProperty("java.home"), "bin", "java").toString();
    }

    public static List<String> arguments(String jdbcUrl) {
        return new ArrayList<>(List.of(
                "-cp", System.getProperty("java.class.path"),
                HealthDataMcpApplication.class.getName(),
                "--spring.profiles.active=stdio",
                "--spring.datasource.url=" + jdbcUrl));
    }

    /** The password under the name used in {@code .env}, kept off the command line. */
    public static Map<String, String> environment() {
        return Map.of("DB_APP_PASSWORD", TestPostgres.password(TestPostgres.APP));
    }
}
