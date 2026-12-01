package ws.probal.healthdata.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import io.modelcontextprotocol.modern.server.McpServer;
import io.modelcontextprotocol.modern.server.transport.StdioMcpTransport;
import ws.probal.healthdata.HealthDataMcpApplication;
import ws.probal.healthdata.support.DatabaseTest;
import ws.probal.healthdata.support.TestPostgres;

/** Which profiles serve MCP. The {@code stdio} and {@code http} servers have their own tests. */
@Testcontainers
class McpStartupTests {

    @Container
    static final PostgreSQLContainer postgres = TestPostgres.create();

    @Test
    void theDefaultProfileServesNoMcp() {
        try (ConfigurableApplicationContext context = start()) {
            assertThat(context.getBeanNamesForType(McpServer.class)).isEmpty();
            assertThat(context.getBeanNamesForType(StdioMcpTransport.class)).isEmpty();
            // Nor a web server: only the http profile listens on the network.
            assertThat(context).isNotInstanceOf(WebServerApplicationContext.class);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"stdio,migrate", "stdio,load", "load,stdio", "http,migrate",
            "http,load", "stdio,http"})
    void unsafeProfileCombinationsAreRefused(String profiles) throws SQLException {
        assertThatThrownBy(() -> start("--spring.profiles.active=" + profiles))
                .hasStackTraceContaining("cannot be combined");

        // Refused before anything ran: the empty database was not migrated.
        try (Connection admin = TestPostgres.connect(postgres, TestPostgres.ADMIN)) {
            assertThat(DatabaseTest.queryString(admin,
                    "SELECT coalesce(to_regclass('public.patient')::text, 'absent')"))
                    .isEqualTo("absent");
        }
    }

    private static ConfigurableApplicationContext start(String... extraArguments) {
        List<String> arguments = new ArrayList<>(List.of(
                "--spring.datasource.url=" + postgres.getJdbcUrl(),
                "--DB_APP_PASSWORD=" + TestPostgres.password(TestPostgres.APP),
                "--DB_OWNER_PASSWORD=" + TestPostgres.password(TestPostgres.OWNER),
                "--DB_LOADER_PASSWORD=" + TestPostgres.password(TestPostgres.LOADER)));
        arguments.addAll(List.of(extraArguments));
        return SpringApplication.run(HealthDataMcpApplication.class,
                arguments.toArray(String[]::new));
    }
}
