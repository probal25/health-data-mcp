package ws.probal.healthdata.persistence.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import ws.probal.healthdata.application.repository.PatientRepository;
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

    static final String FIND_BY_MRN = SELECT + " WHERE mrn = :mrn";

    /** No index covers this: the patient table is small (architecture section 6.4). */
    static final String FIND_BY_NAME_AND_BIRTH_DATE = SELECT + """
             WHERE lower(family_name) = lower(:familyName)
               AND date_of_birth = :dateOfBirth
             ORDER BY given_name, patient_id
             LIMIT :rowLimit
            """;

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
    public Optional<Patient> findByMrn(String mrn) {
        return jdbcClient.sql(FIND_BY_MRN)
                .param("mrn", mrn)
                .query((row, number) -> patient(row))
                .optional();
    }

    @Override
    public Bounded<Patient> findByFamilyNameAndBirthDate(String familyName,
            LocalDate dateOfBirth, ResultLimit limit) {
        return Bounded.of(jdbcClient.sql(FIND_BY_NAME_AND_BIRTH_DATE)
                .param("familyName", familyName)
                .param("dateOfBirth", dateOfBirth)
                .param("rowLimit", limit.value() + 1)
                .query((row, number) -> patient(row))
                .list(), limit);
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
