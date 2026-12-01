package ws.probal.healthdata.mcp.input;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import ws.probal.healthdata.application.access.Caller;

/**
 * STDIO has no authentication, so every call comes from the local developer. Never used in
 * the {@code http} profile.
 */
@Component
@Profile("!http")
class LocalToolCaller implements ToolCaller {

    private static final String LOCAL_DEVELOPER = "local-developer";

    @Override
    public Caller current() {
        return Caller.forNewRequest(LOCAL_DEVELOPER);
    }
}
