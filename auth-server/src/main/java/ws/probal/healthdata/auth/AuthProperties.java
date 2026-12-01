package ws.probal.healthdata.auth;

import java.time.Duration;
import java.util.Map;
import java.util.Objects;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings under {@code healthdata.auth}.
 *
 * @param resource address of the MCP server that tokens are for
 * @param users    password of each demonstration user
 * @param lockout  when wrong passwords lock a user
 */
@ConfigurationProperties("healthdata.auth")
public record AuthProperties(String resource, Map<String, String> users, Lockout lockout) {

    public AuthProperties {
        Objects.requireNonNull(resource, "healthdata.auth.resource");
        Objects.requireNonNull(users, "healthdata.auth.users");
        Objects.requireNonNull(lockout, "healthdata.auth.lockout");
    }

    /**
     * @param maxFailures wrong passwords in a row that lock a user
     * @param duration    how long the user stays locked
     */
    public record Lockout(int maxFailures, Duration duration) {

        public Lockout {
            Objects.requireNonNull(duration, "healthdata.auth.lockout.duration");
            if (maxFailures < 1 || !duration.isPositive()) {
                throw new IllegalArgumentException(
                        "healthdata.auth.lockout needs a positive max-failures and duration");
            }
        }
    }

    /** Leaves out the passwords, so that they cannot reach a log. */
    @Override
    public String toString() {
        return "AuthProperties[resource=" + resource + ", users=" + users.keySet()
                + ", lockout=" + lockout + "]";
    }
}
