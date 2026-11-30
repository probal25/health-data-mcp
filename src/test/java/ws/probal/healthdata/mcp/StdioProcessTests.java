package ws.probal.healthdata.mcp;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.ServerSocket;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import ws.probal.healthdata.support.DatabaseTest;
import ws.probal.healthdata.support.RunningServer;
import ws.probal.healthdata.support.TestPostgres;

/** What the server writes to standard output, and when its process ends. */
class StdioProcessTests extends DatabaseTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Test
    void standardOutputCarriesOnlyProtocolMessagesAndLogsGoToStandardError() throws Exception {
        try (RunningServer server = RunningServer.start(postgres.getJdbcUrl())) {
            server.send(request(1, "tools/list", ""));
            server.nextLine();
            server.send(callHealth(2));
            server.nextLine();
            // Not JSON: the server must not answer with anything that is not a message.
            server.send("not a message");
            server.send(callHealth(3));
            server.nextLine();
            server.closeInput();

            assertThat(server.exitCode()).as(server.errors()).isZero();
            assertThat(server.output()).hasSizeGreaterThanOrEqualTo(3).allSatisfy(line ->
                    assertThat(JSON.readTree(line).path("jsonrpc").asString()).isEqualTo("2.0"));
            assertThat(server.errors()).contains("Connected to PostgreSQL");
        }
    }

    @Test
    void theProcessStaysUpWhileInputIsOpen() throws Exception {
        try (RunningServer server = RunningServer.start(postgres.getJdbcUrl())) {
            server.send(callHealth(1));
            JsonNode first = JSON.readTree(server.nextLine());
            // Longer than a process with only daemon threads would last.
            Thread.sleep(3_000);

            assertThat(server.isAlive()).isTrue();
            server.send(callHealth(2));
            assertThat(JSON.readTree(server.nextLine()).path("id").asInt()).isEqualTo(2);
            assertThat(first.path("result").path("structuredContent").path("database").asString())
                    .isEqualTo("UP");
        }
    }

    @Test
    void closingInputBeforeAnyRequestEndsTheProcess() throws Exception {
        try (RunningServer server = RunningServer.start(postgres.getJdbcUrl())) {
            server.closeInput();

            assertThat(server.exitCode()).as(server.errors()).isZero();
            assertThat(server.output()).isEmpty();
        }
    }

    @Test
    void anUnreachableDatabaseAtStartupEndsTheProcessWithAnError() throws Exception {
        try (RunningServer server = RunningServer.start(unusedDatabaseUrl())) {
            // Input stays open: the failure alone must end the process.
            assertThat(server.exitCode()).as(server.errors()).isNotZero();
            assertThat(server.output()).isEmpty();
            assertThat(server.errors()).doesNotContain(TestPostgres.password(TestPostgres.APP));
        }
    }

    private static String unusedDatabaseUrl() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return "jdbc:postgresql://localhost:" + socket.getLocalPort() + "/healthdata";
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    static String callHealth(int id) {
        return request(id, "tools/call", "\"name\":\"check_health\",\"arguments\":{},");
    }

    /** A request of revision 2026-07-28, which repeats the client's details every time. */
    private static String request(int id, String method, String parameters) {
        return """
                {"jsonrpc":"2.0","id":%d,"method":"%s","params":{%s"_meta":{\
                "io.modelcontextprotocol/protocolVersion":"2026-07-28",\
                "io.modelcontextprotocol/clientInfo":{"name":"test","version":"1"},\
                "io.modelcontextprotocol/clientCapabilities":{}}}}\
                """.formatted(id, method, parameters);
    }
}
