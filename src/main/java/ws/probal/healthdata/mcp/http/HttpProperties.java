package ws.probal.healthdata.mcp.http;

import java.util.Objects;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings under {@code healthdata.http}.
 *
 * @param issuer             the sign-in server whose tokens are accepted
 * @param resource           the address of this server, which tokens must be made for
 * @param toolCallsPerMinute tool calls one user may make in any 60 seconds
 */
@ConfigurationProperties("healthdata.http")
public record HttpProperties(String issuer, String resource, int toolCallsPerMinute) {

    public HttpProperties {
        Objects.requireNonNull(issuer, "healthdata.http.issuer");
        Objects.requireNonNull(resource, "healthdata.http.resource");
        if (toolCallsPerMinute < 1) {
            throw new IllegalArgumentException(
                    "healthdata.http.tool-calls-per-minute must be positive");
        }
    }
}
