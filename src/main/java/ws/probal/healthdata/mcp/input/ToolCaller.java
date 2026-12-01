package ws.probal.healthdata.mcp.input;

import org.springframework.stereotype.Component;

import ws.probal.healthdata.application.access.Caller;

/**
 * Who is calling a tool. STDIO has no authentication, so every call comes from the local
 * developer. Real identities replace this when authentication is added.
 */
@Component
public class ToolCaller {

    private static final String LOCAL_DEVELOPER = "local-developer";

    /** The caller of the tool call being handled; each call is a new request. */
    public Caller current() {
        return Caller.forNewRequest(LOCAL_DEVELOPER);
    }
}
