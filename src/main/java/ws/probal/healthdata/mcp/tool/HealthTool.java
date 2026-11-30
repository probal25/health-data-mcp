package ws.probal.healthdata.mcp.tool;

import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.stereotype.Component;

import ws.probal.healthdata.application.service.HealthService;

/** The {@code check_health} tool. */
@Component
public class HealthTool {

    private final HealthService health;

    HealthTool(HealthService health) {
        this.health = health;
    }

    @McpTool(name = "check_health",
            title = "Check server health",
            description = "Reports whether this health data server and its database are working. "
                    + "Takes no arguments and returns no patient data.",
            generateOutputSchema = true,
            // The defaults describe a tool that may destroy data.
            annotations = @McpTool.McpAnnotations(title = "Check server health",
                    readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    public HealthStatus checkHealth() {
        HealthStatus.State database = health.databaseReachable()
                ? HealthStatus.State.UP
                : HealthStatus.State.DOWN;
        // The server is answering, so overall health depends only on the database.
        return new HealthStatus(database, database);
    }
}
