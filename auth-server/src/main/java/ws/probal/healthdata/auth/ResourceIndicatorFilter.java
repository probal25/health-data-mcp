package ws.probal.healthdata.auth;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Refuses a request that asks for a token for another server (the {@code resource}
 * parameter of RFC 8707). Spring Authorization Server ignores that parameter, and would
 * issue a token for the MCP server to a client that asked for something else.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class ResourceIndicatorFilter extends OncePerRequestFilter {

    private final String resource;

    ResourceIndicatorFilter(AuthProperties settings) {
        this.resource = settings.resource();
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/oauth2/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        String[] requested = request.getParameterValues("resource");
        if (requested != null) {
            for (String value : requested) {
                if (!resource.equals(value)) {
                    // No redirect, and the rejected value is not repeated.
                    response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                    response.setContentType("application/json");
                    response.getWriter().write("{\"error\":\"invalid_target\"}");
                    return;
                }
            }
        }
        chain.doFilter(request, response);
    }
}
