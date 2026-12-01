package ws.probal.healthdata.mcp.error;

/**
 * A failed tool call. Spring AI sends the message to the client, so it must be safe to show.
 * It has no cause on purpose: Spring AI would send the cause's message too.
 */
public class ToolFailure extends RuntimeException {

    ToolFailure(String message) {
        super(message);
    }
}
