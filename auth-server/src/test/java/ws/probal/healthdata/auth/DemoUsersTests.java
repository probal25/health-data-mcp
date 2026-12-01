package ws.probal.healthdata.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;

import org.junit.jupiter.api.Test;

class DemoUsersTests {

    @Test
    void aUserWithoutAPasswordStopsTheStart() {
        var settings = new AuthProperties("http://localhost:8090/mcp", Map.of("clinician-a", " "));

        assertThatThrownBy(() -> new DemoUsersConfiguration().demoUsers(settings))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("clinician-a");
    }

    @Test
    void passwordsAreHashedAndNotPrinted() {
        var settings = new AuthProperties("http://localhost:8090/mcp",
                Map.of("clinician-a", "a-secret-value"));

        var user = new DemoUsersConfiguration().demoUsers(settings)
                .loadUserByUsername("clinician-a");

        assertThat(user.getPassword()).startsWith("{bcrypt}").doesNotContain("a-secret-value");
        assertThat(settings.toString()).doesNotContain("a-secret-value");
    }
}
