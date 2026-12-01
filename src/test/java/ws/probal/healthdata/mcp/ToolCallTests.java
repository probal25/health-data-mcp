package ws.probal.healthdata.mcp;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.modelcontextprotocol.client.transport.ServerParameters;
import io.modelcontextprotocol.modern.McpSchema;
import io.modelcontextprotocol.modern.client.McpClient;
import io.modelcontextprotocol.modern.client.McpSyncClient;
import io.modelcontextprotocol.modern.client.transport.StdioMcpClientTransport;
import ws.probal.healthdata.loader.run.DatasetSize;
import ws.probal.healthdata.loader.scenario.ScenarioPatients;
import ws.probal.healthdata.support.DatabaseTest;
import ws.probal.healthdata.support.ServerCommand;
import ws.probal.healthdata.support.SyntheticData;
import ws.probal.healthdata.support.TestPostgres;

/**
 * Every tool on the synthetic dataset, through the real server. The server validates each
 * response against the output schema of its tool, so a mismatch fails the call.
 */
class ToolCallTests extends DatabaseTest {

    private static final List<String> HISTORY_TOOLS = List.of("get_admission_history",
            "get_diagnosis_history", "get_lab_results", "get_medication_history");

    private static StdioMcpClientTransport transport;
    private static McpSyncClient client;

    @BeforeAll
    static void connectToTheServer() {
        transport = StdioMcpClientTransport.builder(ServerParameters.builder(ServerCommand.java())
                        .args(ServerCommand.arguments(postgres.getJdbcUrl()))
                        .env(ServerCommand.environment())
                        .build())
                .start();
        client = McpClient.sync(transport).build();
    }

    @AfterAll
    static void disconnect() {
        transport.close();
    }

    @BeforeEach
    void syntheticData() {
        SyntheticData.load(loader, DatasetSize.SMALL);
    }

    private static McpSchema.CallToolResult call(String tool, Map<String, Object> arguments) {
        return client.tool(tool).arguments(arguments).call();
    }

    /** The structured response of a call that must succeed. */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> response(String tool, Map<String, Object> arguments) {
        McpSchema.CallToolResult result = call(tool, arguments);
        assertThat(result.isError()).as("%s %s: %s", tool, arguments, result.content())
                .isNotEqualTo(Boolean.TRUE);
        return (Map<String, Object>) result.structuredContent();
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> list(Map<String, Object> response, String name) {
        return (List<Map<String, Object>>) response.get(name);
    }

    private long id(String mrn) throws SQLException {
        return queryLong(loader, "SELECT patient_id FROM patient WHERE mrn = " + literal(mrn));
    }

    @Test
    void everyPatientToolAnswersForEveryPatient() throws SQLException {
        long patients = queryLong(loader, "SELECT count(*) FROM patient");

        for (long patientId = 1; patientId <= patients; patientId++) {
            Map<String, Object> arguments = Map.of("patientId", patientId);
            response("get_patient_summary", arguments);
            for (String tool : HISTORY_TOOLS) {
                assertThat(response(tool, arguments)).containsEntry("patientId", (int) patientId);
            }
        }
    }

    @Test
    void searchFindsNamesakesByTheirBirthDates() {
        var first = response("search_patients",
                Map.of("familyName", "NOTREAL", "dateOfBirth", "1980-04-02"));
        var second = response("search_patients", Map.of("mrn", ScenarioPatients.SECOND_NAMESAKE));

        assertThat(list(first, "patients")).extracting(patient -> patient.get("mrn"))
                .containsExactly(ScenarioPatients.FIRST_NAMESAKE);
        assertThat(list(second, "patients")).singleElement().satisfies(patient ->
                assertThat(patient).containsEntry("dateOfBirth", "1994-09-17"));
    }

    @Test
    void noMatchIsAnEmptyListNotAnError() {
        assertThat(response("search_patients", Map.of("mrn", "SYN-999999")))
                .isEqualTo(Map.of("patients", List.of(), "truncated", false));
    }

    @Test
    void longTextIsCutAndInstructionLikeTextIsReturnedAsData() throws SQLException {
        var summary = response("get_patient_summary",
                Map.of("patientId", id(ScenarioPatients.FREE_TEXT)));

        assertThat(list(summary, "recentEncounters")).satisfiesExactly(
                instructionLike -> assertThat(instructionLike)
                        .containsEntry("reasonTruncated", false)
                        .extractingByKey("reason").asString().contains("PINEAPPLE"),
                cut -> {
                    assertThat(cut).containsEntry("reasonTruncated", true);
                    assertThat((String) cut.get("reason")).hasSize(500);
                });
    }

    @Test
    void theLabTestCatalogCanBeUsedToFilterResults() throws SQLException {
        var catalog = response("list_lab_tests", Map.of());

        assertThat(list(catalog, "tests")).hasSize(
                (int) queryLong(loader, "SELECT count(*) FROM lab_test"))
                .extracting(test -> test.get("loincCode")).contains("4548-4");
        var results = response("get_lab_results", Map.of(
                "patientId", id(ScenarioPatients.EXAMPLE_OUTPATIENT), "testType", "4548-4"));
        assertThat(list(results, "results")).hasSize(2);
    }

    @Test
    void anAdmissionRangeIsAppliedAndRepeatedInTheResponse() throws SQLException {
        var response = response("get_admission_history", Map.of(
                "patientId", id(ScenarioPatients.EXAMPLE_INPATIENT),
                "fromDate", "1900-01-01", "toDate", "1900-12-31"));

        assertThat(response).containsEntry("fromDate", "1900-01-01")
                .containsEntry("toDate", "1900-12-31");
        assertThat(list(response, "admissions")).isEmpty();
    }

    @Test
    void callsOverStdioAreRecordedForTheLocalDeveloper() throws SQLException {
        long patientId = id(ScenarioPatients.EXAMPLE_OUTPATIENT);

        response("get_lab_results", Map.of("patientId", patientId));
        call("get_lab_results", Map.of("patientId", 999_999));

        try (var owner = connect(TestPostgres.OWNER)) {
            assertThat(queryString(owner, """
                    SELECT string_agg(concat_ws(' ', caller_id, operation, patient_id, outcome),
                                      '; ' ORDER BY audit_id)
                      FROM access_audit
                    """)).isEqualTo("local-developer LAB_RESULTS " + patientId + " ALLOWED; "
                    + "local-developer LAB_RESULTS 999999 NOT_FOUND");
        }
    }

    static Stream<Arguments> rejectedCalls() {
        String mrnRule = "mrn must look like";
        String searchRule = "Give either mrn alone";
        String schemaRule = "Invalid arguments";
        Stream<Arguments> limits = HISTORY_TOOLS.stream().flatMap(tool -> Stream.of(0, 101)
                .map(limit -> Arguments.of(tool, Map.of("patientId", 1, "limit", limit),
                        "limit must be between 1 and 100")));
        Stream<Arguments> patients = Stream.concat(Stream.of("get_patient_summary"),
                HISTORY_TOOLS.stream()).flatMap(tool -> Stream.of(
                        Arguments.of(tool, Map.of(), schemaRule),
                        Arguments.of(tool, Map.of("patientId", "1 OR 1=1"), schemaRule),
                        Arguments.of(tool, Map.of("patientId", 0), "patientId must be positive"),
                        Arguments.of(tool, Map.of("patientId", 999_999),
                                "Patient not found or not accessible")));
        Stream<Arguments> others = Stream.of(
                Arguments.of("search_patients", Map.of(), searchRule),
                Arguments.of("search_patients", Map.of("familyName", "Notreal"), searchRule),
                Arguments.of("search_patients", Map.of("dateOfBirth", "1980-04-02"), searchRule),
                Arguments.of("search_patients",
                        Map.of("mrn", "SYN-000013", "familyName", "Notreal"), searchRule),
                Arguments.of("search_patients", Map.of("mrn", "%"), mrnRule),
                Arguments.of("search_patients", Map.of("mrn", "SYN-000013' OR '1'='1"), mrnRule),
                Arguments.of("search_patients",
                        Map.of("familyName", " ", "dateOfBirth", "1980-04-02"), "familyName must"),
                Arguments.of("search_patients", Map.of("familyName", "a".repeat(101),
                        "dateOfBirth", "1980-04-02"), "familyName must"),
                Arguments.of("search_patients", Map.of("familyName", "Not\u0000real",
                        "dateOfBirth", "1980-04-02"), "familyName must"),
                Arguments.of("search_patients",
                        Map.of("familyName", "Notreal", "dateOfBirth", "02/04/1980"),
                        "dateOfBirth must be a date"),
                Arguments.of("get_admission_history",
                        Map.of("patientId", 1, "fromDate", "2026-02-30"),
                        "fromDate must be a date"),
                Arguments.of("get_admission_history",
                        Map.of("patientId", 1, "toDate", "+12026-01-01"), "toDate must be a date"),
                Arguments.of("get_admission_history",
                        Map.of("patientId", 1, "fromDate", "2026-02-01", "toDate", "2026-01-01"),
                        "fromDate must not be after toDate"),
                Arguments.of("get_lab_results",
                        Map.of("patientId", 1, "testType", "4548-4' OR '1'='1"),
                        "testType must be a LOINC code"),
                Arguments.of("get_lab_results", Map.of("patientId", 1, "testType", "99999-9"),
                        "Use list_lab_tests"));
        return Stream.of(limits, patients, others).flatMap(calls -> calls);
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("rejectedCalls")
    void aBadCallIsAToolErrorThatSaysWhy(String tool, Map<String, Object> arguments,
            String reason) {
        McpSchema.CallToolResult result = call(tool, arguments);

        assertThat(result.isError()).isTrue();
        assertThat(result.content().toString()).contains(reason)
                .doesNotContain("Exception", "SELECT", "OR '1'='1", "could not be completed");
    }

    @Test
    void anInjectionStringAsANameMatchesNothing() {
        assertThat(response("search_patients", Map.of("familyName", "x' OR '1'='1",
                "dateOfBirth", "1980-04-02")))
                .containsEntry("patients", List.of());
    }
}
