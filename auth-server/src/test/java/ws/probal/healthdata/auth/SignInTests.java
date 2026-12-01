package ws.probal.healthdata.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.CookieManager;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The sign-in a client performs, against the running server. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "healthdata.auth.users.clinician-a=test-only-a",
        "healthdata.auth.users.clinician-b=test-only-b",
        "healthdata.auth.users.clinician-none=test-only-none"})
class SignInTests {

    private static final String RESOURCE = "http://localhost:8090/mcp";
    private static final String REDIRECT = "http://localhost:8765/callback";
    private static final String VERIFIER = "a-test-verifier-that-is-long-enough-for-pkce-123456";

    @LocalServerPort
    int port;

    private final HttpClient browser = HttpClient.newBuilder().cookieHandler(new CookieManager())
            .build();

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

    private static Map<String, String> authorization() {
        Map<String, String> request = new LinkedHashMap<>();
        request.put("response_type", "code");
        request.put("client_id", "claude-code");
        request.put("redirect_uri", REDIRECT);
        request.put("scope", "health.read");
        request.put("state", "test-state");
        request.put("resource", RESOURCE);
        request.put("code_challenge", challenge(VERIFIER));
        request.put("code_challenge_method", "S256");
        return request;
    }

    /** Follows the sign-in as a browser would, and returns what reaches the client. */
    private Map<String, String> signIn(String user, String password, Map<String, String> request)
            throws Exception {
        URI address = address("/oauth2/authorize?" + form(request));
        for (int step = 0; step < 8; step++) {
            HttpResponse<String> response = browser.send(HttpRequest.newBuilder(address)
                    .header("Accept", "text/html").build(),
                    HttpResponse.BodyHandlers.ofString());
            Matcher csrf = Pattern.compile("name=\"_csrf\"[^>]*value=\"([^\"]+)\"")
                    .matcher(response.body());
            if (response.statusCode() == 200 && csrf.find()) {
                response = post("/login", Map.of("username", user, "password", password,
                        "_csrf", csrf.group(1)));
            }
            String next = response.headers().firstValue("Location").orElse(null);
            if (next == null || next.contains("/login?error")) {
                return Map.of();
            }
            if (next.startsWith(request.get("redirect_uri"))) {
                return parameters(URI.create(next).getRawQuery());
            }
            URI target = address.resolve(next);
            // The server names itself by its configured port, the test by its random one.
            address = address(target.getRawPath()
                    + (target.getRawQuery() == null ? "" : "?" + target.getRawQuery()));
        }
        return Map.of();
    }

    private HttpResponse<String> token(String code, String verifier, String resource)
            throws Exception {
        return post("/oauth2/token", Map.of("grant_type", "authorization_code",
                "client_id", "claude-code", "code", code, "redirect_uri", REDIRECT,
                "code_verifier", verifier, "resource", resource));
    }

    private URI address(String pathAndQuery) {
        return URI.create("http://localhost:" + port + pathAndQuery);
    }

    private HttpResponse<String> get(String pathAndQuery) throws IOException, InterruptedException {
        return browser.send(HttpRequest.newBuilder(address(pathAndQuery)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, Map<String, String> fields)
            throws IOException, InterruptedException {
        return browser.send(HttpRequest.newBuilder(address(path))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form(fields)))
                .build(), HttpResponse.BodyHandlers.ofString());
    }

    private static String form(Map<String, String> fields) {
        return fields.entrySet().stream()
                .map(field -> field.getKey() + "="
                        + URLEncoder.encode(field.getValue(), StandardCharsets.UTF_8))
                .collect(Collectors.joining("&"));
    }

    private static Map<String, String> parameters(String query) {
        return Pattern.compile("&").splitAsStream(query)
                .map(pair -> pair.split("=", 2))
                .collect(Collectors.toMap(pair -> pair[0],
                        pair -> URLDecoder.decode(pair[1], StandardCharsets.UTF_8)));
    }

    private static String challenge(String verifier) {
        try {
            return Base64.getUrlEncoder().withoutPadding().encodeToString(MessageDigest
                    .getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
