package ws.probal.healthdata.mcp.http;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Logs requests refused before they reach a tool: no or bad token, missing scope, browser
 * origin or rate limit. Tokens, query strings and bodies are never logged. Refused patient
 * access is in the audit log instead.
 */
@Order(Ordered.HIGHEST_PRECEDENCE)
class RefusedRequestLog extends OncePerRequestFilter {

    private static final Logger LOG = LoggerFactory.getLogger(RefusedRequestLog.class);

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        chain.doFilter(request, response);
        int status = response.getStatus();
        if (status == 401 || status == 403 || status == 429) {
            LOG.warn("Refused {} {} with status {}", request.getMethod(),
                    request.getRequestURI(), status);
        }
    }
}
