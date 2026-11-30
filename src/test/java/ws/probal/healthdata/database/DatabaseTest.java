package ws.probal.healthdata.database;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.postgresql.util.PSQLException;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Base class for schema tests: one migrated database shared by all of them and emptied
 * before each test. Statements really commit, because some triggers run at commit.
 * Data is written as the loader role.
 */
abstract class DatabaseTest {

    static final String CHECK_VIOLATION = "23514";
    static final String UNIQUE_VIOLATION = "23505";
    static final String EXCLUSION_VIOLATION = "23P01";
    static final String FOREIGN_KEY_VIOLATION = "23503";
    static final String RESTRICT_VIOLATION = "23001";
    static final String NOT_NULL_VIOLATION = "23502";
    static final String INSUFFICIENT_PRIVILEGE = "42501";
    static final String READ_ONLY_TRANSACTION = "25006";
    static final String INVALID_TRANSACTION_STATE = "25000";

    static final String TABLES = "patient, encounter, admission, diagnosis_code, diagnosis, "
            + "lab_test, lab_result, drug, medication";

    static final PostgreSQLContainer postgres = TestPostgres.create();

    static {
        postgres.start();
        Flyway.configure()
                .dataSource(postgres.getJdbcUrl(), TestPostgres.OWNER,
                        TestPostgres.password(TestPostgres.OWNER))
                .load()
                .migrate();
    }

    Connection loader;

    @BeforeEach
    void emptyDatabase() throws SQLException {
        try (Connection owner = connect(TestPostgres.OWNER)) {
            execute(owner, "TRUNCATE " + TABLES + " RESTART IDENTITY CASCADE");
        }
        loader = connect(TestPostgres.LOADER);
    }

    @AfterEach
    void closeLoader() throws SQLException {
        loader.close();
    }

    static Connection connect(String role) throws SQLException {
        return TestPostgres.connect(postgres, role);
    }

    static void execute(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    static String queryString(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery(sql)) {
            assertThat(rows.next()).as("a row from: %s", sql).isTrue();
            return rows.getString(1);
        }
    }

    static long queryLong(Connection connection, String sql) throws SQLException {
        return Long.parseLong(queryString(connection, sql));
    }

    static void loadExamples(Connection connection) throws SQLException {
        try (var script = DatabaseTest.class.getResourceAsStream("/fixtures/section-6-7-examples.sql")) {
            execute(connection, new String(script.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static void assertViolation(ThrowingCallable action, String sqlState, String constraint) {
        Throwable thrown = catchThrowable(action);

        assertThat(thrown).isInstanceOf(PSQLException.class);
        PSQLException error = (PSQLException) thrown;
        assertThat(error.getSQLState()).as(error.getMessage()).isEqualTo(sqlState);
        assertThat(error.getServerErrorMessage().getConstraint()).as(error.getMessage())
                .isEqualTo(constraint);
    }

    static void assertSqlState(ThrowingCallable action, String sqlState) {
        Throwable thrown = catchThrowable(action);

        assertThat(thrown).isInstanceOf(SQLException.class);
        assertThat(((SQLException) thrown).getSQLState()).as(thrown.getMessage()).isEqualTo(sqlState);
    }

    /** A valid row as column names and SQL literals. Tests change only what they examine. */
    static final class Row {

        private final String table;
        private final Map<String, String> values = new LinkedHashMap<>();

        private Row(String table) {
            this.table = table;
        }

        static Row of(String table) {
            return new Row(table);
        }

        Row with(String column, Object sqlLiteral) {
            values.put(column, String.valueOf(sqlLiteral));
            return this;
        }

        /** Applies changes written as "column=literal; column=literal". */
        Row change(String changes) {
            for (String change : changes.split(";")) {
                String[] parts = change.split("=", 2);
                with(parts[0].strip(), parts[1].strip());
            }
            return this;
        }

        void insert(Connection connection) throws SQLException {
            execute(connection, sql());
        }

        long insertReturning(Connection connection, String idColumn) throws SQLException {
            return queryLong(connection, sql() + " RETURNING " + idColumn);
        }

        private String sql() {
            return "INSERT INTO " + table + " (" + String.join(", ", values.keySet()) + ") VALUES ("
                    + values.values().stream().collect(Collectors.joining(", ")) + ")";
        }
    }

    static Row patient() {
        return Row.of("patient")
                .with("mrn", "'SYN-000001'")
                .with("given_name", "'Asha'")
                .with("family_name", "'Testpatient'")
                .with("date_of_birth", "'1968-03-14'")
                .with("sex_at_birth", "'FEMALE'");
    }

    static Row encounter(long patientId) {
        return Row.of("encounter")
                .with("patient_id", patientId)
                .with("encounter_class", "'OUTPATIENT'")
                .with("started_at", "'2026-05-11 09:00Z'");
    }

    static Row inpatientEncounter(long patientId, String startedAt, String endedAt) {
        return encounter(patientId)
                .with("encounter_class", "'INPATIENT'")
                .with("started_at", literal(startedAt))
                .with("ended_at", literal(endedAt));
    }

    static Row admission(long encounterId) {
        return Row.of("admission")
                .with("encounter_id", encounterId)
                .with("admission_type", "'EMERGENCY'")
                .with("admission_source", "'EMERGENCY_DEPT'")
                .with("ward", "'Medical Ward A'")
                .with("admitted_at", "'2026-05-11 12:00Z'");
    }

    static Row diagnosisCode() {
        return Row.of("diagnosis_code")
                .with("diagnosis_code", "'E11.9'")
                .with("description", "'Type 2 diabetes mellitus without complications'");
    }

    static Row diagnosis(long encounterId) {
        return Row.of("diagnosis")
                .with("encounter_id", encounterId)
                .with("diagnosis_code", "'E11.9'")
                .with("diagnosis_role", "'PRIMARY'")
                .with("recorded_at", "'2026-05-11 09:20Z'");
    }

    static Row labTest() {
        return Row.of("lab_test")
                .with("loinc_code", "'4548-4'")
                .with("test_name", "'Hemoglobin A1c'")
                .with("default_unit", "'%'");
    }

    static Row labResult(long encounterId, long labTestId) {
        return Row.of("lab_result")
                .with("encounter_id", encounterId)
                .with("lab_test_id", labTestId)
                .with("status", "'FINAL'")
                .with("value_numeric", "8.4")
                .with("result_unit", "'%'")
                .with("collected_at", "'2026-05-11 09:15Z'")
                .with("resulted_at", "'2026-05-11 13:00Z'");
    }

    static Row drug() {
        return Row.of("drug")
                .with("generic_name", "'Metformin'")
                .with("strength", "'500 mg'")
                .with("dosage_form", "'Oral tablet'");
    }

    static Row medication(long encounterId, long drugId) {
        return Row.of("medication")
                .with("encounter_id", encounterId)
                .with("drug_id", drugId)
                .with("dose_amount", "500")
                .with("dose_unit", "'mg'")
                .with("route", "'ORAL'")
                .with("frequency", "'BID'")
                .with("status", "'ACTIVE'")
                .with("ordered_at", "'2026-05-11 09:25Z'")
                .with("start_date", "'2026-05-11'");
    }

    static String literal(String value) {
        return value == null ? "NULL" : "'" + value + "'";
    }
}
