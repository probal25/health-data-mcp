package ws.probal.healthdata.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.Map;

import org.junit.jupiter.api.Test;

class DemoUsersTests {

    private static AuthProperties settings(String password) {
        return new AuthProperties("http://localhost:8090/mcp",
                Map.of("clinician-a", password),
                new AuthProperties.Lockout(5, Duration.ofMinutes(5)));
    }

    private static LoginLockout lockout(AuthProperties settings) {
        return new DemoUsersConfiguration().loginLockout(settings);
    }

    @Test
    void aUserWithoutAPasswordStopsTheStart() {
        var settings = settings(" ");

        assertThatThrownBy(() -> new DemoUsersConfiguration().demoUsers(settings, lockout(settings)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("clinician-a");
    }

    @Test
    void passwordsAreHashedAndNotPrinted() {
        var settings = settings("a-secret-value");

        var user = new DemoUsersConfiguration().demoUsers(settings, lockout(settings))
                .loadUserByUsername("clinician-a");

        assertThat(user.getPassword()).startsWith("{bcrypt}").doesNotContain("a-secret-value");
        assertThat(settings.toString()).doesNotContain("a-secret-value");
    }
}
