package ws.probal.healthdata.persistence.repository;

import java.sql.Types;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import ws.probal.healthdata.application.repository.AccessAuditRepository;
import ws.probal.healthdata.domain.access.AccessEvent;

/**
 * SQL that appends to the audit log, in a transaction of its own. It is the only write of
 * the application: its sessions are read-only by default, so this transaction says otherwise.
 * The grants allow no other write.
 */
@Repository
class JdbcAccessAuditRepository implements AccessAuditRepository {

    private static final String INSERT = """
            INSERT INTO access_audit (caller_id, operation, patient_id, outcome, request_id)
            VALUES (:callerId, :operation, :patientId, :outcome, :requestId)
            """;

    private final JdbcClient jdbcClient;
    private final TransactionTemplate ownTransaction;

    JdbcAccessAuditRepository(JdbcClient jdbcClient, PlatformTransactionManager transactions) {
        this.jdbcClient = jdbcClient;
        this.ownTransaction = new TransactionTemplate(transactions);
        this.ownTransaction.setPropagationBehavior(
                TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Override
    public void record(List<AccessEvent> events) {
        ownTransaction.executeWithoutResult(status -> {
            // Must be the first statement of the transaction.
            jdbcClient.sql("SET TRANSACTION READ WRITE").update();
            events.forEach(this::insert);
        });
    }

    private void insert(AccessEvent event) {
        jdbcClient.sql(INSERT)
                .param("callerId", event.callerId())
                .param("operation", event.operation().name())
                .param("patientId", event.patientId().isPresent()
                        ? event.patientId().getAsLong() : null, Types.BIGINT)
                .param("outcome", event.outcome().name())
                .param("requestId", event.requestId())
                .update();
    }
}
