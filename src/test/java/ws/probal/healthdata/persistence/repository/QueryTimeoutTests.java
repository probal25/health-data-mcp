package ws.probal.healthdata.persistence.repository;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.SQLException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.QueryTimeoutException;

import ws.probal.healthdata.application.repository.PatientRepository;
import ws.probal.healthdata.support.RetrievalTest;
import ws.probal.healthdata.support.TestPostgres;

/** A query that gets no answer is abandoned. */
class QueryTimeoutTests extends RetrievalTest {

    @Autowired
    PatientRepository patients;

    @Test
    @Timeout(30)
    void aBlockedQueryIsCancelled() throws SQLException {
        try (Connection owner = connect(TestPostgres.OWNER)) {
            owner.setAutoCommit(false);
            execute(owner, "LOCK TABLE patient IN ACCESS EXCLUSIVE MODE");

            assertThatThrownBy(() -> patients.findById(1))
                    .isInstanceOf(QueryTimeoutException.class);

            owner.rollback();
        }
    }
}
