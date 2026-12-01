package ws.probal.healthdata.persistence.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.core.simple.JdbcClient.StatementSpec;
import org.springframework.stereotype.Repository;

import ws.probal.healthdata.application.repository.PatientRepository;
import ws.probal.healthdata.domain.access.ReadScope;
import ws.probal.healthdata.domain.patient.Patient;
import ws.probal.healthdata.domain.patient.SexAtBirth;
import ws.probal.healthdata.domain.query.Bounded;
import ws.probal.healthdata.domain.query.ResultLimit;

/** SQL for patients. */
@Repository
class JdbcPatientRepository implements PatientRepository {

    private static final String SELECT = """
            SELECT patient_id, mrn, given_name, family_name, date_of_birth, sex_at_birth
              FROM patient
            """;

    static final String FIND_BY_ID = SELECT + " WHERE patient_id = :patientId";

    /** Filtering here, not afterwards, keeps the limit and "more exist" correct. */
    private static final String ASSIGNED = """
             AND EXISTS (SELECT 1
                           FROM patient_assignment a
                          WHERE a.patient_id = patient.patient_id
                            AND a.caller_id = :callerId)
            """;

    static String findByMrnSql(ReadScope scope) {
        return SELECT + " WHERE mrn = :mrn" + restriction(scope);
    }

    /** No index covers the name: the patient table is small (architecture section 6.4). */
    static String findByNameAndBirthDateSql(ReadScope scope) {
        return SELECT + """
                 WHERE lower(family_name) = lower(:familyName)
                   AND date_of_birth = :dateOfBirth
                """ + restriction(scope) + """
                 ORDER BY given_name, patient_id
                 LIMIT :rowLimit
                """;
    }

    private static String restriction(ReadScope scope) {
        return switch (scope) {
            case ReadScope.Everyone everyone -> "";
            case ReadScope.AssignedTo assigned -> ASSIGNED;
        };
    }

    private final JdbcClient jdbcClient;

    JdbcPatientRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public Optional<Patient> findById(long patientId) {
        return jdbcClient.sql(FIND_BY_ID)
                .param("patientId", patientId)
                .query((row, number) -> patient(row))
                .optional();
    }

    @Override
    public Optional<Patient> findByMrn(String mrn, ReadScope scope) {
        return restrict(jdbcClient.sql(findByMrnSql(scope)), scope)
                .param("mrn", mrn)
                .query((row, number) -> patient(row))
                .optional();
    }

    @Override
    public Bounded<Patient> findByFamilyNameAndBirthDate(String familyName,
            LocalDate dateOfBirth, ReadScope scope, ResultLimit limit) {
        return Bounded.of(restrict(jdbcClient.sql(findByNameAndBirthDateSql(scope)), scope)
                .param("familyName", familyName)
                .param("dateOfBirth", dateOfBirth)
                .param("rowLimit", limit.value() + 1)
                .query((row, number) -> patient(row))
                .list(), limit);
    }

    private static StatementSpec restrict(StatementSpec statement, ReadScope scope) {
        return scope instanceof ReadScope.AssignedTo assigned
                ? statement.param("callerId", assigned.callerId())
                : statement;
    }

    private static Patient patient(ResultSet row) throws SQLException {
        return new Patient(
                row.getLong("patient_id"),
                row.getString("mrn"),
                row.getString("given_name"),
                row.getString("family_name"),
                Columns.date(row, "date_of_birth"),
                Columns.value(row, "sex_at_birth", SexAtBirth.class));
    }
}
