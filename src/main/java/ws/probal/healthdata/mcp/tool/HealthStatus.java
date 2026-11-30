package ws.probal.healthdata.mcp.tool;

/** Response of {@code check_health}. It deliberately says nothing about the cause of a failure. */
public record HealthStatus(State status, State database) {

    public enum State {
        UP, DOWN
    }
}
