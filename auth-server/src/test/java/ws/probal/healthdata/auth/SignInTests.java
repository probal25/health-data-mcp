package ws.probal.healthdata.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.util.Base64;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The sign-in a client performs, against the running server. */
class SignInTests extends SignInTest {

    @Test
    void aUserGetsATokenForTheMcpServerThatLastsOneHour() throws Exception {
        String code = signIn("clinician-a", "test-only-a", authorization()).get("code");

        HttpResponse<String> response = token(code, VERIFIER, RESOURCE);

        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode body = JsonMapper.builder().build().readTree(response.body());
        assertThat(body.has("refresh_token")).isFalse();
        JsonNode claims = JsonMapper.builder().build().readTree(Base64.getUrlDecoder()
                .decode(body.path("access_token").asString().split("\\.")[1]));
        assertThat(claims.path("sub").asString()).isEqualTo("clinician-a");
        assertThat(claims.path("iss").asString()).isEqualTo("http://localhost:9000");
        assertThat(claims.path("aud").toString()).contains(RESOURCE);
        assertThat(claims.path("scope").toString()).isEqualTo("[\"health.read\"]");
        assertThat(claims.path("exp").asLong() - claims.path("iat").asLong()).isEqualTo(3600);
    }

    @Test
    void aWrongPasswordGivesNoCode() throws Exception {
        assertThat(signIn("clinician-a", "test-only-b", authorization())).doesNotContainKey("code");
    }

    @Test
    void aCodeNeedsItsVerifier() throws Exception {
        String code = signIn("clinician-a", "test-only-a", authorization()).get("code");

        assertThat(token(code, "another-verifier-that-is-long-enough-for-pkce-12345", RESOURCE)
                .statusCode()).isEqualTo(400);
    }

    @Test
    void aRequestWithoutPkceGivesNoCode() throws Exception {
        Map<String, String> request = authorization();
        request.remove("code_challenge");
        request.remove("code_challenge_method");

        assertThat(signIn("clinician-a", "test-only-a", request)).doesNotContainKey("code");
    }

    @ParameterizedTest
    @ValueSource(strings = {"http://localhost:9999/callback", "http://evil.example/callback"})
    void anotherRedirectAddressGivesNoCode(String redirect) throws Exception {
        Map<String, String> request = authorization();
        request.put("redirect_uri", redirect);

        assertThat(signIn("clinician-a", "test-only-a", request)).doesNotContainKey("code");
    }

    @ParameterizedTest
    @ValueSource(strings = {"http://localhost:8090/other", "http://elsewhere.example/mcp", ""})
    void aRequestForAnotherServerIsRefused(String resource) throws Exception {
        Map<String, String> request = authorization();
        request.put("resource", resource);

        HttpResponse<String> response = get("/oauth2/authorize?" + form(request));

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.body()).isEqualTo("{\"error\":\"invalid_target\"}");
    }

    @Test
    void aCodeCannotBeExchangedForAnotherServer() throws Exception {
        String code = signIn("clinician-a", "test-only-a", authorization()).get("code");

        HttpResponse<String> response = token(code, VERIFIER, "http://elsewhere.example/mcp");

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(response.body()).contains("invalid_target");
    }
}
