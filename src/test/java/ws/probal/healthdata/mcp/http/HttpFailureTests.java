package ws.probal.healthdata.mcp.http;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.http.HttpResponse;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.util.stream.Stream;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

import ws.probal.healthdata.loader.run.DatasetSize;
import ws.probal.healthdata.support.HttpServerTest;
import ws.probal.healthdata.support.SyntheticData;
import ws.probal.healthdata.support.TestDatabaseFaults;
import ws.probal.healthdata.support.TestPostgres;

/**
 * Failures over HTTP: the database or its audit log cannot be used, or the request makes no
 * sense. No patient data and no internal details may leave the server.
 */
@TestPropertySource(properties = {"spring.datasource.hikari.maximum-pool-size=1",
        "healthdata.http.tool-calls-per-minute=1000"})
class HttpFailureTests extends HttpServerTest {

    private static final String FAILED = "The request could not be completed. Reference:";

    private static final String[] INTERNALS = {"Exception", "org.spring", "ws.probal", "jdbc",
            "SELECT ", "healthdata_app", "\tat "};

    @Autowired
    DataSource pool;

    private String token;
    private String ownPatient;

    @BeforeEach
    void syntheticData() throws SQLException {
        SyntheticData.load(loader, DatasetSize.SMALL);
        token = ISSUER.token("clinician-a");
        ownPatient = "{\"patientId\":" + queryLong(loader,
                "SELECT patient_id FROM patient WHERE mrn = 'SYN-000001'") + "}";
    }

    private HttpResponse<String> summary() {
        return callTool(token, "get_patient_summary", ownPatient);
    }

    private static void assertFailedWithoutDetails(HttpResponse<String> response) {
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("\"isError\":true", FAILED)
                .doesNotContain("SYN-").doesNotContain(INTERNALS);
    }

    private void assertWorking() {
        assertThat(summary().body()).contains("SYN-000001").doesNotContain(FAILED);
    }

    @Test
    void noPatientDataLeavesWhenTheAccessCannotBeRecorded() throws SQLException {
        try (Connection owner = connect(TestPostgres.OWNER)) {
            execute(owner, "REVOKE INSERT ON access_audit FROM healthdata_app");
            try {
                assertFailedWithoutDetails(summary());
                assertFailedWithoutDetails(callTool(token, "search_patients",
                        "{\"mrn\":\"SYN-000001\"}"));
            } finally {
                execute(owner, "GRANT INSERT ON access_audit TO healthdata_app");
            }
        }
        assertWorking();
    }

    @Test
    void aCallFailsWhenNoConnectionIsFreeAndTheNextOneWorks() throws SQLException {
        try (Connection onlyOne = pool.getConnection()) {
            assertThat(onlyOne.isValid(1)).isTrue();

            assertFailedWithoutDetails(summary());
        }
        assertWorking();
    }

    @Test
    void anUnresponsiveDatabaseFailsTheCallInBoundedTimeAndRecovers() {
        assertWorking();

        TestDatabaseFaults.pause(postgres);
        try {
            long started = System.nanoTime();

            assertFailedWithoutDetails(summary());
            assertThat(Duration.ofNanos(System.nanoTime() - started))
                    .isLessThan(Duration.ofSeconds(30));
        } finally {
            TestDatabaseFaults.unpause(postgres);
        }
        assertWorking();
    }

    static Stream<Arguments> senselessRequests() {
        String nested = "[".repeat(20_000) + "]".repeat(20_000);
        return Stream.of(
                Arguments.of("an unknown tool", "no_such_tool", "{}"),
                Arguments.of("arguments that are not an object", "get_patient_summary", "7"),
                Arguments.of("a very large argument", "search_patients",
                        "{\"mrn\":\"" + "A".repeat(2_000_000) + "\"}"),
                Arguments.of("deeply nested arguments", "search_patients",
                        "{\"mrn\":" + nested + "}"),
                Arguments.of("broken JSON", "search_patients", "{\"mrn\":"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("senselessRequests")
    void aSenselessRequestGetsNoDataAndNoInternals(String name, String tool, String arguments) {
        HttpResponse<String> response = callTool(token, tool, arguments);

        assertThat(response.statusCode()).isLessThan(500);
        // A refusal may show the expected format of an MRN, but no records.
        assertThat(response.body()).doesNotContain("structuredContent", "familyName\":")
                .doesNotContain(INTERNALS);
        assertThat(response.body().length()).isLessThan(2_000);
        assertWorking();
    }

    @Test
    void otherMethodsAndPathsShowNothing() {
        for (String path : new String[] {"/", "/mcp", "/error", "/actuator"}) {
            HttpResponse<String> response = get(path);

            assertThat(response.statusCode()).as(path).isEqualTo(401);
            assertThat(response.body()).as(path).isEmpty();
        }
    }
}
