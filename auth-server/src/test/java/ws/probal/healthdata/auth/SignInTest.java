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

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * Base class for tests against the running server: invented users, and the steps a browser and
 * a client perform to sign in.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "healthdata.auth.users.clinician-a=test-only-a",
        "healthdata.auth.users.clinician-b=test-only-b",
        "healthdata.auth.users.clinician-none=test-only-none"})
abstract class SignInTest {

    static final String RESOURCE = "http://localhost:8090/mcp";
    static final String REDIRECT = "http://localhost:8765/callback";
    static final String VERIFIER = "a-test-verifier-that-is-long-enough-for-pkce-123456";

    @LocalServerPort
    int port;

    /** Keeps its cookies, as one browser does. */
    HttpClient browser = newBrowser();

    static HttpClient newBrowser() {
        return HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
    }

    static Map<String, String> authorization() {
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
    Map<String, String> signIn(String user, String password, Map<String, String> request)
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

    HttpResponse<String> token(String code, String verifier, String resource)
            throws Exception {
        return post("/oauth2/token", Map.of("grant_type", "authorization_code",
                "client_id", "claude-code", "code", code, "redirect_uri", REDIRECT,
                "code_verifier", verifier, "resource", resource));
    }

    /** Signs in with a refused password and returns the page the browser then shows. */
    String afterRefusal(String user, String password, Map<String, String> request)
            throws Exception {
        assertThat(signIn(user, password, request)).isEmpty();
        return get("/login?error").body();
    }

    private URI address(String pathAndQuery) {
        return URI.create("http://localhost:" + port + pathAndQuery);
    }

    HttpResponse<String> get(String pathAndQuery) throws IOException, InterruptedException {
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

    static String form(Map<String, String> fields) {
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
