package ws.probal.healthdata.mcp.http;

import java.io.IOException;
import java.time.Duration;
import java.util.Optional;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Limits the tool calls of each signed-in user; other requests, such as listing tools, are
 * free. The {@code Mcp-Method} header can be trusted for this, because the transport
 * refuses a request whose header differs from the method in its body.
 */
class ToolCallRateLimitFilter extends OncePerRequestFilter {

    private static final Logger LOG = LoggerFactory.getLogger(ToolCallRateLimitFilter.class);

    private final SlidingWindowLimiter limiter;

    ToolCallRateLimitFilter(SlidingWindowLimiter limiter) {
        this.limiter = limiter;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        Authentication user = SecurityContextHolder.getContext().getAuthentication();
        String method = request.getHeader("Mcp-Method");
        if (user != null && method != null && method.strip().equals("tools/call")) {
            Optional<Duration> wait = limiter.tryAcquire(user.getName());
            if (wait.isPresent()) {
                LOG.warn("Rate limit reached by {}", user.getName());
                // Whole seconds, rounded up.
                long seconds = wait.get().plusMillis(999).toSeconds();
                response.setHeader("Retry-After", String.valueOf(seconds));
                response.setStatus(429);
                // A client may show its model only this text, not the status or header.
                response.setContentType(MediaType.TEXT_PLAIN_VALUE);
                response.getWriter().write("Too many tool calls. Try again in " + seconds
                        + " seconds.");
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
