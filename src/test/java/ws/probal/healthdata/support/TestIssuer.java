package ws.probal.healthdata.support;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.function.Consumer;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;

/**
 * Stands in for the sign-in server: publishes its metadata and key, and signs tokens, so
 * that the real token checks of the application run.
 */
public final class TestIssuer {

    public static final String RESOURCE = "http://localhost:8090/mcp";

    private final RSAKey key = newKey();
    private final String address;

    private TestIssuer(int port) {
        this.address = "http://localhost:" + port;
    }

    private void listen(int port) {
        try {
            HttpServer server = HttpServer.create(
                    new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
            String metadata = """
                    {"issuer":"%1$s","jwks_uri":"%1$s/keys",
                     "authorization_endpoint":"%1$s/authorize","token_endpoint":"%1$s/token",
                     "response_types_supported":["code"],"subject_types_supported":["public"]}
                    """.formatted(address);
            String keys = new JWKSet(key.toPublicJWK()).toString();
            server.createContext("/", exchange -> {
                byte[] body = (exchange.getRequestURI().getPath().equals("/keys")
                        ? keys : metadata).getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, body.length);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(body);
                }
            });
            server.setExecutor(null);
            server.start();
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    /** A running issuer on a free port. */
    public static TestIssuer start() {
        TestIssuer issuer = notYetRunning(freePort());
        issuer.run();
        return issuer;
    }

    /** An issuer that signs tokens but answers nothing until {@link #run}. */
    public static TestIssuer notYetRunning(int port) {
        return new TestIssuer(port);
    }

    public void run() {
        listen(URI.create(address).getPort());
    }

    private static int freePort() {
        try (ServerSocket socket = new ServerSocket(0, 0, InetAddress.getLoopbackAddress())) {
            return socket.getLocalPort();
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    public String address() {
        return address;
    }

    /** A valid token of the user, changed as the test needs. */
    public String token(String user, Consumer<JWTClaimsSet.Builder> changes) {
        Instant now = Instant.now();
        JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder()
                .issuer(address)
                .subject(user)
                .audience(List.of(RESOURCE))
                .claim("scope", List.of("health.read"))
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plusSeconds(600)));
        changes.accept(claims);
        return sign(claims.build(), key);
    }

    public String token(String user) {
        return token(user, claims -> {
        });
    }

    /** A token with the right claims, signed with a key this issuer does not publish. */
    public String forgedToken(String user) {
        return sign(new JWTClaimsSet.Builder().issuer(address).subject(user)
                .audience(RESOURCE).claim("scope", List.of("health.read"))
                .expirationTime(Date.from(Instant.now().plusSeconds(600))).build(), newKey());
    }

    private static String sign(JWTClaimsSet claims, RSAKey with) {
        try {
            SignedJWT token = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256)
                    .keyID(with.getKeyID()).build(), claims);
            token.sign(new RSASSASigner(with));
            return token.serialize();
        } catch (JOSEException failure) {
            throw new IllegalStateException(failure);
        }
    }

    private static RSAKey newKey() {
        try {
            return new RSAKeyGenerator(2048).keyID(java.util.UUID.randomUUID().toString())
                    .generate();
        } catch (JOSEException failure) {
            throw new IllegalStateException(failure);
        }
    }
}
