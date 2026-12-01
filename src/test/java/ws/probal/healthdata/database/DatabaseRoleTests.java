package ws.probal.healthdata.database;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import java.sql.Connection;
import java.sql.SQLException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import ws.probal.healthdata.support.DatabaseTest;
import ws.probal.healthdata.support.TestPostgres;

class DatabaseRoleTests extends DatabaseTest {

    @Test
    void applicationCanReadEveryTable() throws SQLException {
        loadExamples(loader);

        try (Connection app = connect(TestPostgres.APP)) {
            for (String table : TABLES.split(", ")) {
                assertThat(queryLong(app, "SELECT count(*) FROM " + table)).as(table).isPositive();
            }
        }
    }

    @Test
    void applicationSessionsAreReadOnlyByDefault() throws SQLException {
        try (Connection app = connect(TestPostgres.APP)) {
            assertSqlState(() -> execute(app, "DELETE FROM patient"), READ_ONLY_TRANSACTION);
        }
    }

    /** The grants must hold even after a session switches the read-only default off. */
    @ParameterizedTest
    @ValueSource(strings = {
            "INSERT INTO diagnosis_code (diagnosis_code, description) VALUES ('X', 'X')",
            "UPDATE patient SET given_name = 'X'",
            "DELETE FROM patient",
            "TRUNCATE medication",
            "CREATE TABLE intruder (id int)",
            "CREATE TEMPORARY TABLE intruder (id int)",
            "CREATE SCHEMA intruder",
            "ALTER TABLE patient ADD COLUMN intruder int",
            "DROP TABLE medication",
            "SELECT * FROM flyway_schema_history",
            "SET ROLE healthdata_owner"
    })
    void applicationCannotWriteOrChangeTheSchema(String sql) throws SQLException {
        try (Connection app = connect(TestPostgres.APP)) {
            execute(app, "SET default_transaction_read_only = off");

            assertSqlState(() -> execute(app, sql), INSUFFICIENT_PRIVILEGE);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "DELETE FROM medication",
            "TRUNCATE medication",
            "CREATE TABLE intruder (id int)",
            "ALTER TABLE patient DISABLE TRIGGER ALL",
            "DROP TABLE medication",
            "SELECT * FROM flyway_schema_history",
            "SET ROLE healthdata_owner"
    })
    void loaderCannotDeleteOrChangeTheSchema(String sql) {
        assertSqlState(() -> execute(loader, sql), INSUFFICIENT_PRIVILEGE);
    }

    /** The audit log is the one thing the application writes, and it can only add to it. */
    @Test
    void applicationCanOnlyAddAuditEntries() throws SQLException {
        try (Connection app = connect(TestPostgres.APP)) {
            assertSqlState(() -> auditEntry().insert(app), READ_ONLY_TRANSACTION);

            execute(app, "SET default_transaction_read_only = off");
            auditEntry().insert(app);

            for (String sql : new String[] {"SELECT * FROM access_audit",
                    "UPDATE access_audit SET caller_id = 'x'", "DELETE FROM access_audit",
                    "TRUNCATE access_audit",
                    "INSERT INTO patient_assignment (caller_id, patient_id) VALUES ('x', 1)",
                    "DELETE FROM patient_assignment"}) {
                assertSqlState(() -> execute(app, sql), INSUFFICIENT_PRIVILEGE);
            }
        }
        try (Connection owner = connect(TestPostgres.OWNER)) {
            assertThat(queryLong(owner, "SELECT count(*) FROM access_audit")).isOne();
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "SELECT * FROM access_audit",
            "INSERT INTO access_audit (caller_id, operation, outcome, request_id) "
                    + "VALUES ('x', 'x', 'NO_MATCH', gen_random_uuid())",
            "UPDATE patient_assignment SET caller_id = 'x'",
            "DELETE FROM patient_assignment"
    })
    void loaderCannotTouchTheAuditLogOrChangeAssignments(String sql) {
        assertSqlState(() -> execute(loader, sql), INSUFFICIENT_PRIVILEGE);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            caller_id=' '                      | ck_access_audit_caller_not_blank
            operation=''                       | ck_access_audit_operation_not_blank
            outcome='MAYBE'; patient_id=1      | ck_access_audit_outcome
            patient_id=NULL                    | ck_access_audit_patient
            outcome='NO_MATCH'                 | ck_access_audit_patient
            """)
    void rejectsAnIncompleteAuditEntry(String changes, String constraint) throws SQLException {
        try (Connection owner = connect(TestPostgres.OWNER)) {
            assertViolation(() -> auditEntry().change(changes).insert(owner), CHECK_VIOLATION,
                    constraint);
        }
    }

    @Test
    void rejectsAnAssignmentWithoutACaller() throws SQLException {
        long patientId = patient().insertReturning(loader, "patient_id");

        assertViolation(() -> assignment(" ", patientId).insert(loader), CHECK_VIOLATION,
                "ck_patient_assignment_caller_not_blank");
    }

    @Test
    void loaderCanInsertAndUpdate() {
        assertThatCode(() -> {
            loadExamples(loader);
            execute(loader, "UPDATE patient SET given_name = 'Changed' WHERE patient_id = 1");
        }).doesNotThrowAnyException();
    }

    @Test
    void projectRolesHaveNoAdministrativePowers() throws SQLException {
        assertThat(queryString(loader, """
                SELECT concat_ws(',', count(*),
                       bool_or(rolsuper OR rolcreaterole OR rolcreatedb OR rolreplication OR rolbypassrls))
                  FROM pg_roles
                 WHERE rolname IN ('healthdata_owner', 'healthdata_loader', 'healthdata_app')
                """)).isEqualTo("3,f");
    }
}
