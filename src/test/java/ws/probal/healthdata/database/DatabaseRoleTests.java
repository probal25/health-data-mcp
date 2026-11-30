package ws.probal.healthdata.database;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import java.sql.Connection;
import java.sql.SQLException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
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
