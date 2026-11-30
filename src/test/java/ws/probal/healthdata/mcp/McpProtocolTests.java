package ws.probal.healthdata.mcp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
    void onlyTheHealthToolIsOfferedAndItIsReadOnly() {
        assertThat(client.listTools().list().tools()).singleElement().satisfies(tool -> {
            assertThat(tool.name()).isEqualTo("check_health");
            assertThat(tool.description()).contains("no patient data");
            assertThat(tool.annotations().readOnlyHint()).isTrue();
            assertThat(tool.annotations().destructiveHint()).isFalse();
            assertThat(tool.annotations().idempotentHint()).isTrue();
            assertThat(tool.annotations().openWorldHint()).isFalse();
            assertThat(tool.outputSchema().toString()).contains("status", "database");
        });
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
