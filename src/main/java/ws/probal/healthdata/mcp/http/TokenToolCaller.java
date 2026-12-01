package ws.probal.healthdata.mcp.http;

import org.springframework.context.annotation.Profile;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import ws.probal.healthdata.application.access.Caller;
import ws.probal.healthdata.mcp.input.ToolCaller;

/**
 * The user named by the token of the current request. The transport runs a tool on the
 * thread of its request. Without a verified token this fails: it never falls back to
 * another identity.
 */
@Component
@Profile("http")
class TokenToolCaller implements ToolCaller {

    @Override
    public Caller current() {
        Authentication user = SecurityContextHolder.getContext().getAuthentication();
        if (!(user instanceof JwtAuthenticationToken token) || !token.isAuthenticated()) {
            throw new IllegalStateException("A tool call arrived without a verified token");
        }
        return Caller.forNewRequest(token.getToken().getSubject());
    }
}
