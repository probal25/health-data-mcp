package ws.probal.healthdata.mcp.input;

import ws.probal.healthdata.application.access.Caller;

/** Who is calling a tool. Each way of serving MCP answers this in its own way. */
public interface ToolCaller {

    /** The caller of the tool call being handled; each call is a new request. */
    Caller current();
}
