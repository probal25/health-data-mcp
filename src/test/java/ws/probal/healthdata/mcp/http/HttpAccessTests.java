package ws.probal.healthdata.mcp.http;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.web.server.autoconfigure.ServerProperties;
import org.springframework.test.context.TestPropertySource;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import ws.probal.healthdata.loader.run.DatasetSize;
import ws.probal.healthdata.support.HttpServerTest;
import ws.probal.healthdata.support.SyntheticData;
import ws.probal.healthdata.support.TestIssuer;
import ws.probal.healthdata.support.TestPostgres;

/** Who gets in over HTTP, and what each signed-in user can read. */
@ExtendWith(OutputCaptureExtension.class)
// The matrix makes more calls in a minute than one user is normally allowed.
@TestPropertySource(properties = "healthdata.http.tool-calls-per-minute=1000")
class HttpAccessTests extends HttpServerTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static final List<String> PATIENT_TOOLS = List.of("get_patient_summary",
            "get_admission_history", "get_diagnosis_history", "get_lab_results",
            "get_medication_history");

    @Autowired
    ServerProperties server;

    /** The small dataset, with the demonstration assignments. */
    @BeforeEach
    void syntheticData() {
        SyntheticData.load(loader, DatasetSize.SMALL);
    }

    private long id(String mrn) throws SQLException {
        return queryLong(loader, "SELECT patient_id FROM patient WHERE mrn = " + literal(mrn));
    }

    private static JsonNode result(HttpResponse<String> response) {
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        return JSON.readTree(response.body()).path("result");
    }

    private List<String> audit() throws SQLException {
        try (var owner = connect(TestPostgres.OWNER)) {
            String entries = queryString(owner, """
                    SELECT coalesce(string_agg(concat_ws(' ', caller_id, operation,
                                    coalesce(patient_id::text, '-'), outcome),
                                    ';' ORDER BY audit_id), '')
                      FROM access_audit
                    """);
            return entries.isEmpty() ? List.of() : List.of(entries.split(";"));
        }
    }

    @Test
    void onlyTheLocalMachineIsListenedTo() {
        assertThat(server.getAddress().isLoopbackAddress()).isTrue();
    }

    @Test
    void theMetadataSaysWhereToSignIn() {
        for (String path : List.of("/.well-known/oauth-protected-resource",
                "/.well-known/oauth-protected-resource/mcp")) {
            HttpResponse<String> response = get(path);

            assertThat(response.statusCode()).isEqualTo(200);
            JsonNode metadata = JSON.readTree(response.body());
            assertThat(metadata.path("resource").asString()).isEqualTo(TestIssuer.RESOURCE);
            assertThat(metadata.path("authorization_servers").toString())
                    .isEqualTo("[\"" + ISSUER.address() + "\"]");
            assertThat(metadata.path("scopes_supported").toString())
                    .isEqualTo("[\"health.read\"]");
        }
    }

    static Stream<Arguments> unacceptableTokens() {
        return Stream.of(
                Arguments.of("no token", null),
                Arguments.of("not a token", "nonsense"),
                Arguments.of("signed with another key", ISSUER.forgedToken("clinician-a")),
                Arguments.of("expired", ISSUER.token("clinician-a", claims -> claims
                        .expirationTime(Date.from(Instant.now().minusSeconds(3600))))),
                Arguments.of("for another server", ISSUER.token("clinician-a",
                        claims -> claims.audience("http://elsewhere.example/mcp"))),
                Arguments.of("without an audience", ISSUER.token("clinician-a",
                        claims -> claims.audience((String) null))),
                Arguments.of("from another issuer", ISSUER.token("clinician-a",
                        claims -> claims.issuer("http://elsewhere.example"))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("unacceptableTokens")
    void anUnacceptableTokenIsRefusedAndNothingIsRead(String name, String token,
            CapturedOutput output) throws SQLException {
        for (String tool : List.of("get_patient_summary", "check_health")) {
            HttpResponse<String> response = callTool(token, tool,
                    tool.equals("check_health") ? "{}" : "{\"patientId\":1}");

            assertThat(response.statusCode()).isEqualTo(401);
            assertThat(response.headers().firstValue("WWW-Authenticate")).get().asString()
                    .contains("resource_metadata=");
            assertThat(response.body()).doesNotContain("SYN-");
        }
        assertThat(audit()).isEmpty();
        assertThat(output).contains("Refused POST /mcp with status 401");
        if (token != null) {
            assertThat(output).doesNotContain(token);
        }
    }

    @Test
    void aTokenWithoutTheReadScopeIsRefused(CapturedOutput output) throws SQLException {
        String token = ISSUER.token("clinician-a",
                claims -> claims.claim("scope", List.of("something.else")));

        HttpResponse<String> response = callTool(token, "get_patient_summary",
                "{\"patientId\":1}");

        assertThat(response.statusCode()).isEqualTo(403);
        assertThat(response.headers().firstValue("WWW-Authenticate")).get().asString()
                .contains("insufficient_scope");
        assertThat(audit()).isEmpty();
        assertThat(output).contains("Refused POST /mcp with status 403");
    }

    @ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"http://evil.example",
            "http://localhost:8090", "null"})
    void aBrowserOriginIsRefusedEvenWithAValidToken(String origin) throws SQLException {
        HttpResponse<String> response = callTool(ISSUER.token("clinician-a"),
                "get_patient_summary", "{\"patientId\":1}", "Origin", origin);

        assertThat(response.statusCode()).isEqualTo(403);
        assertThat(audit()).isEmpty();
    }

    /** SYN-000001 belongs to clinician-a and SYN-000009 to clinician-b. */
    static Stream<Arguments> matrix() {
        return Stream.of(
                new Object[] {"clinician-a", "SYN-000001", true},
                new Object[] {"clinician-a", "SYN-000009", false},
                new Object[] {"clinician-b", "SYN-000001", false},
                new Object[] {"clinician-b", "SYN-000009", true},
                new Object[] {"clinician-none", "SYN-000001", false},
                new Object[] {"local-developer", "SYN-000001", false})
                .flatMap(row -> PATIENT_TOOLS.stream()
                        .map(tool -> Arguments.of(tool, row[0], row[1], row[2])));
    }

    @ParameterizedTest(name = "{0} by {1} on {2}: {3}")
    @MethodSource("matrix")
    void aUserReadsOnlyAssignedPatients(String tool, String user, String mrn, boolean allowed)
            throws SQLException {
        long patientId = id(mrn);

        JsonNode result = result(callTool(ISSUER.token(user), tool,
                "{\"patientId\":" + patientId + "}"));

        assertThat(result.path("isError").asBoolean(false)).isEqualTo(!allowed);
        if (!allowed) {
            assertThat(result.path("content").toString())
                    .contains("Patient not found or not accessible").doesNotContain("SYN-");
        }
        assertThat(audit()).singleElement().asString()
                .startsWith(user + " ")
                .endsWith(" " + patientId + (allowed ? " ALLOWED" : " DENIED"));
    }

    @Test
    void searchShowsEachUserOnlyTheirPatients() throws SQLException {
        String arguments = "{\"mrn\":\"SYN-000001\"}";
        long patientId = id("SYN-000001");

        JsonNode own = result(callTool(ISSUER.token("clinician-a"), "search_patients",
                arguments));
        JsonNode other = result(callTool(ISSUER.token("clinician-b"), "search_patients",
                arguments));

        assertThat(own.path("structuredContent").path("patients")).hasSize(1);
        assertThat(other.path("structuredContent").path("patients")).isEmpty();
        assertThat(audit()).containsExactly(
                "clinician-a SEARCH_PATIENTS " + patientId + " ALLOWED",
                "clinician-b SEARCH_PATIENTS - NO_MATCH");
    }

    @Test
    void anySignedInUserMayUseTheToolsWithoutPatientData() {
        String token = ISSUER.token("clinician-none");

        for (String tool : List.of("check_health", "list_lab_tests")) {
            assertThat(result(callTool(token, tool, "{}")).path("isError").asBoolean(false))
                    .isFalse();
        }
        JsonNode tools = result(post(token, "tools/list", null, ""));
        assertThat(tools.path("tools")).hasSize(8);
    }

    /** Requests share server threads, so one user's identity must not stay on a thread. */
    @Test
    void concurrentUsersKeepTheirOwnIdentity() throws SQLException {
        long first = id("SYN-000001");
        String own = ISSUER.token("clinician-a");
        String other = ISSUER.token("clinician-b");

        List<Map.Entry<Boolean, Boolean>> outcomes = java.util.stream.IntStream.range(0, 40)
                .parallel()
                .mapToObj(number -> Map.entry(number % 2 == 0, result(callTool(
                        number % 2 == 0 ? own : other, "get_diagnosis_history",
                        "{\"patientId\":" + first + "}")).path("isError").asBoolean(false)))
                .toList();

        assertThat(outcomes).allSatisfy(outcome ->
                assertThat(outcome.getValue()).isEqualTo(!outcome.getKey()));
        assertThat(audit()).hasSize(40).allSatisfy(entry -> assertThat(entry).matches(
                "clinician-a .* ALLOWED|clinician-b .* DENIED"));
    }
}
