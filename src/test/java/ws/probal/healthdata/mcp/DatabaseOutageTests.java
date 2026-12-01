package ws.probal.healthdata.mcp;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import tools.jackson.databind.json.JsonMapper;
import ws.probal.healthdata.support.RunningServer;
import ws.probal.healthdata.support.TestPostgres;

/** A database that stops while the server runs. Uses its own container, because it stops it. */
@Testcontainers
class DatabaseOutageTests {

    @Container
    static final PostgreSQLContainer postgres = TestPostgres.create();

    /** Every tool that reads data, with valid arguments. */
    private static final Map<String, String> DATA_CALLS = Map.of(
            "search_patients", "{\"mrn\":\"SYN-000001\"}",
            "list_lab_tests", "{}",
            "get_patient_summary", "{\"patientId\":1}",
            "get_admission_history", "{\"patientId\":1}",
            "get_diagnosis_history", "{\"patientId\":1}",
            "get_lab_results", "{\"patientId\":1}",
            "get_medication_history", "{\"patientId\":1}");

    @Test
    void toolsReportTheOutageWithoutDetails() throws Exception {
        String url = postgres.getJdbcUrl();
        String port = String.valueOf(postgres.getFirstMappedPort());
        try (RunningServer server = RunningServer.start(url)) {
            server.send(StdioProcessTests.callHealth(1));
            assertThat(server.nextLine()).contains("\"UP\"");

            postgres.stop();
            server.send(StdioProcessTests.callHealth(2));
            String response = server.nextLine();

            var result = JsonMapper.builder().build().readTree(response).path("result");
            assertThat(result.path("isError").asBoolean(false)).isFalse();
            assertThat(result.path("structuredContent").path("status").asString())
                    .isEqualTo("DOWN");
            assertThat(result.path("structuredContent").path("database").asString())
                    .isEqualTo("DOWN");
            assertThat(response).doesNotContain(port, "localhost", "jdbc", "Exception",
                    TestPostgres.APP);

            int id = 2;
            for (var call : DATA_CALLS.entrySet()) {
                server.send(StdioProcessTests.callHealth(++id)
                        .replace("check_health", call.getKey())
                        .replace("\"arguments\":{}", "\"arguments\":" + call.getValue()));

                assertThat(server.nextLine())
                        .as(call.getKey())
                        .contains("\"isError\":true",
                                "The request could not be completed. Reference:")
                        .doesNotContain(port, "localhost", "jdbc", "Exception", "SELECT",
                                TestPostgres.APP);
            }
            server.closeInput();
            assertThat(server.exitCode()).as(server.errors()).isZero();
        }
    }
}
