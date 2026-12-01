package ws.probal.healthdata.support;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Base class for tests over HTTP: the real application in the {@code http} profile on a
 * random port, trusting a {@link TestIssuer}.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("http")
public abstract class HttpServerTest extends DatabaseTest {

    protected static final TestIssuer ISSUER = TestIssuer.start();

    private static final String META = """
            "_meta":{"io.modelcontextprotocol/protocolVersion":"2026-07-28",\
            "io.modelcontextprotocol/clientInfo":{"name":"test","version":"1"},\
            "io.modelcontextprotocol/clientCapabilities":{}}""";

    private final HttpClient client = HttpClient.newHttpClient();

    @LocalServerPort
    protected int port;

    @DynamicPropertySource
    static void application(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", () -> TestPostgres.APP);
        registry.add("spring.datasource.password", () -> TestPostgres.password(TestPostgres.APP));
        registry.add("healthdata.http.issuer", ISSUER::address);
    }

    /** A tool call as a client sends it. {@code token} may be {@code null}. */
    protected HttpResponse<String> callTool(String token, String tool, String arguments,
            String... extraHeaders) {
        return post(token, "tools/call", tool,
                "\"name\":\"" + tool + "\",\"arguments\":" + arguments + ",", extraHeaders);
    }

    /**
     * @param headerMethod what the {@code Mcp-Method} header says; the body always carries
     *                     the same method unless {@code extraHeaders} replaces the header
     */
    protected HttpResponse<String> post(String token, String headerMethod, String name,
            String parameters, String... extraHeaders) {
        String body = "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"" + headerMethod
                + "\",\"params\":{" + parameters + META + "}}";
        var headers = new java.util.LinkedHashMap<String, String>(Map.of(
                "Content-Type", "application/json",
                "Accept", "application/json, text/event-stream",
                "MCP-Protocol-Version", "2026-07-28",
                "Mcp-Method", headerMethod));
        if (name != null) {
            headers.put("Mcp-Name", name);
        }
        if (token != null) {
            headers.put("Authorization", "Bearer " + token);
        }
        for (int i = 0; i < extraHeaders.length; i += 2) {
            headers.put(extraHeaders[i], extraHeaders[i + 1]);
        }
        HttpRequest.Builder request = HttpRequest.newBuilder(address("/mcp"))
                .POST(HttpRequest.BodyPublishers.ofString(body));
        headers.forEach(request::header);
        return send(request.build());
    }

    protected HttpResponse<String> get(String path) {
        return send(HttpRequest.newBuilder(address(path)).build());
    }

    private URI address(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private HttpResponse<String> send(HttpRequest request) {
        try {
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException failure) {
            throw new java.io.UncheckedIOException(failure);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(interrupted);
        }
    }
}
