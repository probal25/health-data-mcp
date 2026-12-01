package ws.probal.healthdata.auth;

import java.util.Map;
import java.util.Objects;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings under {@code healthdata.auth}.
 *
 * @param resource address of the MCP server that tokens are for
 * @param users    password of each demonstration user
 */
@ConfigurationProperties("healthdata.auth")
public record AuthProperties(String resource, Map<String, String> users) {

    public AuthProperties {
        Objects.requireNonNull(resource, "healthdata.auth.resource");
        Objects.requireNonNull(users, "healthdata.auth.users");
    }

    /** Leaves out the passwords, so that they cannot reach a log. */
    @Override
    public String toString() {
        return "AuthProperties[resource=" + resource + ", users=" + users.keySet() + "]";
    }
}
