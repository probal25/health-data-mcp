package ws.probal.healthdata.mcp;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import tools.jackson.databind.json.JsonMapper;
import ws.probal.healthdata.support.RunningServer;
import ws.probal.healthdata.support.TestPostgres;

/** A database that stops while the server runs. Uses its own container, because it stops it. */
@Testcontainers
class DatabaseOutageTests {

    @Container
    static final PostgreSQLContainer postgres = TestPostgres.create();

    @Test
    void theToolReportsTheOutageWithoutDetails() throws Exception {
        String url = postgres.getJdbcUrl();
        String port = String.valueOf(postgres.getFirstMappedPort());
        try (RunningServer server = RunningServer.start(url)) {
            server.send(StdioProcessTests.callHealth(1));
            assertThat(server.nextLine()).contains("\"UP\"");

            postgres.stop();
            server.send(StdioProcessTests.callHealth(2));
            String response = server.nextLine();

            var result = JsonMapper.builder().build().readTree(response).path("result");
            assertThat(result.path("isError").asBoolean(false)).isFalse();
            assertThat(result.path("structuredContent").path("status").asString())
                    .isEqualTo("DOWN");
            assertThat(result.path("structuredContent").path("database").asString())
                    .isEqualTo("DOWN");
            assertThat(response).doesNotContain(port, "localhost", "jdbc", "Exception",
                    TestPostgres.APP);
            server.closeInput();
            assertThat(server.exitCode()).as(server.errors()).isZero();
        }
    }
}
