package ws.probal.healthdata.mcp.http;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.sql.SQLException;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.context.TestPropertySource;

import ws.probal.healthdata.support.HttpServerTest;
import ws.probal.healthdata.support.TestPostgres;

/** The rate limit over HTTP, set to three. Each test uses users of its own. */
@TestPropertySource(properties = "healthdata.http.tool-calls-per-minute=3")
class HttpRateLimitTests extends HttpServerTest {

    private static String newUser() {
        return ISSUER.token("user-" + UUID.randomUUID());
    }

    private HttpResponse<String> health(String token) {
        return callTool(token, "check_health", "{}");
    }

    @Test
    void aUserOverTheLimitWaitsWhileOthersCarryOn() throws SQLException {
        String busy = newUser();
        for (int call = 0; call < 3; call++) {
            assertThat(health(busy).statusCode()).isEqualTo(200);
        }

        HttpResponse<String> refused = callTool(busy, "get_patient_summary",
                "{\"patientId\":1}");

        assertThat(refused.statusCode()).isEqualTo(429);
        assertThat(Long.parseLong(refused.headers().firstValue("Retry-After").orElseThrow()))
                .isBetween(1L, 60L);
        // The same wait in words, for a client that shows only the body.
        assertThat(refused.body()).isEqualTo("Too many tool calls. Try again in "
                + refused.headers().firstValue("Retry-After").orElseThrow() + " seconds.");
        try (var owner = connect(TestPostgres.OWNER)) {
            assertThat(queryLong(owner, "SELECT count(*) FROM access_audit")).isZero();
        }
        assertThat(health(newUser()).statusCode()).isEqualTo(200);
        // Only tool calls are limited.
        assertThat(post(busy, "tools/list", null, "").statusCode()).isEqualTo(200);
    }

    @Test
    void otherRequestsAndRefusedOnesUseNoAllowance() {
        String token = newUser();
        for (int request = 0; request < 10; request++) {
            assertThat(post(token, "tools/list", null, "").statusCode()).isEqualTo(200);
            assertThat(health("nonsense").statusCode()).isEqualTo(401);
        }

        assertThat(health(token).statusCode()).isEqualTo(200);
    }

    /** The limit reads the header, so a tool call must not pass under another name. */
    @ParameterizedTest
    @ValueSource(strings = {"tools/list", "TOOLS/CALL", "tools/call/x"})
    void aToolCallCannotHideBehindAnotherMethodHeader(String header) throws SQLException {
        HttpResponse<String> response = callTool(newUser(), "get_patient_summary",
                "{\"patientId\":1}", "Mcp-Method", header);

        assertThat(response.statusCode()).isEqualTo(400);
        try (var owner = connect(TestPostgres.OWNER)) {
            assertThat(queryLong(owner, "SELECT count(*) FROM access_audit")).isZero();
        }
    }
}
