package ws.probal.healthdata.persistence.repository;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import ws.probal.healthdata.application.repository.AssignmentRepository;

/** SQL for patient assignments. */
@Repository
class JdbcAssignmentRepository implements AssignmentRepository {

    static final String IS_ASSIGNED = """
            SELECT EXISTS (SELECT 1
                             FROM patient_assignment
                            WHERE caller_id = :callerId
                              AND patient_id = :patientId)
            """;

    private final JdbcClient jdbcClient;

    JdbcAssignmentRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public boolean isAssigned(String callerId, long patientId) {
        return jdbcClient.sql(IS_ASSIGNED)
                .param("callerId", callerId)
                .param("patientId", patientId)
                .query(Boolean.class)
                .single();
    }
}
