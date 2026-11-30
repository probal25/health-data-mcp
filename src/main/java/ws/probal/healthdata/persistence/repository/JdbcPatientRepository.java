package ws.probal.healthdata.persistence.repository;

import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import ws.probal.healthdata.application.repository.PatientRepository;
import ws.probal.healthdata.domain.patient.Patient;
import ws.probal.healthdata.domain.patient.SexAtBirth;

/** SQL for patients. */
@Repository
class JdbcPatientRepository implements PatientRepository {

    static final String FIND_BY_ID = """
            SELECT patient_id, mrn, given_name, family_name, date_of_birth, sex_at_birth
              FROM patient
             WHERE patient_id = :patientId
            """;

    private final JdbcClient jdbcClient;

    JdbcPatientRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public Optional<Patient> findById(long patientId) {
        return jdbcClient.sql(FIND_BY_ID)
                .param("patientId", patientId)
                .query((row, number) -> new Patient(
                        row.getLong("patient_id"),
                        row.getString("mrn"),
                        row.getString("given_name"),
                        row.getString("family_name"),
                        Columns.date(row, "date_of_birth"),
                        Columns.value(row, "sex_at_birth", SexAtBirth.class)))
                .optional();
    }
}
