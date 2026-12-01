package ws.probal.healthdata.mcp.http;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.ServerSocket;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import ws.probal.healthdata.support.HttpServerTest;
import ws.probal.healthdata.support.TestIssuer;

/**
 * The sign-in server cannot be reached when the server starts and when the first request
 * arrives: nobody gets in, and no restart is needed once it is back.
 */
class SignInServerOutageTests extends HttpServerTest {

    private static final TestIssuer LATE_ISSUER = TestIssuer.notYetRunning(unusedPort());

    @DynamicPropertySource
    static void anIssuerThatIsDown(DynamicPropertyRegistry registry) {
        // The base class sets healthdata.http.issuer, so replace the setting that reads it.
        registry.add("spring.security.oauth2.resourceserver.jwt.issuer-uri",
                LATE_ISSUER::address);
    }

    private static int unusedPort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    @Test
    void requestsAreRefusedWithoutDetailsUntilTheSignInServerAnswers() {
        String token = LATE_ISSUER.token("clinician-a");

        HttpResponse<String> refused = callTool(token, "check_health", "{}");

        assertThat(refused.statusCode()).isGreaterThanOrEqualTo(400);
        assertThat(refused.body()).doesNotContain("Exception", "org.spring", "localhost",
                "\"result\"", token);

        LATE_ISSUER.run();

        assertThat(callTool(token, "check_health", "{}").statusCode()).isEqualTo(200);
    }
}
