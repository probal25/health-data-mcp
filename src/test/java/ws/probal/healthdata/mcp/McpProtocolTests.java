package ws.probal.healthdata.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;
import java.util.Map;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import io.modelcontextprotocol.client.transport.ServerParameters;
import io.modelcontextprotocol.modern.McpSchema;
import io.modelcontextprotocol.modern.client.McpClient;
import io.modelcontextprotocol.modern.client.McpSyncClient;
import io.modelcontextprotocol.modern.client.transport.StdioMcpClientTransport;
import ws.probal.healthdata.support.DatabaseTest;
import ws.probal.healthdata.support.ServerCommand;

/** The MCP SDK client talking to the real server process over standard input and output. */
class McpProtocolTests extends DatabaseTest {

    private static StdioMcpClientTransport transport;
    private static McpSyncClient client;

    @BeforeAll
    static void connectToTheServer() {
        transport = StdioMcpClientTransport.builder(ServerParameters.builder(ServerCommand.java())
                        .args(ServerCommand.arguments(postgres.getJdbcUrl()))
                        .env(ServerCommand.environment())
                        .build())
                .start();
        client = McpClient.sync(transport).build();
    }

    @AfterAll
    static void disconnect() {
        transport.close();
    }

    @Test
    void theServerDescribesItself() {
        McpSchema.DiscoverResult server = client.discover();

        assertThat(server.supportedVersions()).containsExactly("2026-07-28");
        assertThat(server.instructions()).contains("synthetic");
        assertThat(server.capabilities().tools()).isNotNull();
        assertThat(server.capabilities().resources()).isNull();
        assertThat(server.capabilities().prompts()).isNull();
        assertThat(server.capabilities().completions()).isNull();
    }

    @Test
    void everyOfferedToolIsReadOnly() {
        var tools = client.listTools().list().tools();

        assertThat(tools).extracting(McpSchema.Tool::name)
                .containsExactlyInAnyOrder("check_health", "search_patients", "list_lab_tests",
                        "get_patient_summary", "get_admission_history", "get_diagnosis_history",
                        "get_lab_results", "get_medication_history");
        assertThat(tools).allSatisfy(tool -> {
            assertThat(tool.annotations().readOnlyHint()).isTrue();
            assertThat(tool.annotations().destructiveHint()).isFalse();
            assertThat(tool.annotations().idempotentHint()).isTrue();
            assertThat(tool.annotations().openWorldHint()).isFalse();
            assertThat(tool.outputSchema()).isNotEmpty();
        });
    }

    /** The server validates the response against the output schema before sending it. */
    @Test
    void labResultsWithEmptyValuesMatchTheirSchema() throws SQLException {
        loadExamples(loader);

        McpSchema.CallToolResult result = client.tool("get_lab_results")
                .arguments(Map.of("patientId", 2)).call();

        assertThat(result.isError()).as(result.content().toString()).isNotEqualTo(Boolean.TRUE);
        assertThat(result.structuredContent().toString())
                .contains("PENDING", "2823-3")
                .doesNotContain("null");
    }

    @Test
    void anUnknownPatientIsAToolError() {
        McpSchema.CallToolResult result = client.tool("get_lab_results")
                .arguments(Map.of("patientId", 999_999)).call();

        assertThat(result.isError()).isTrue();
        assertThat(result.content().toString()).contains("Patient not found or not accessible");
    }

    @Test
    void theHealthToolReportsAWorkingDatabase() {
        McpSchema.CallToolResult result = client.tool("check_health").arguments(Map.of()).call();

        assertThat(result.isError()).isNotEqualTo(Boolean.TRUE);
        assertThat(result.structuredContent())
                .isEqualTo(Map.of("status", "UP", "database", "UP"));
    }

    @Test
    void anUnknownToolIsRejected() {
        assertThatThrownBy(() -> client.tool("run_sql").arguments(Map.of()).call())
                .hasMessageContaining("run_sql");
    }
}
