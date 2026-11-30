package ws.probal.healthdata.persistence.health;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import ws.probal.healthdata.application.repository.DatabaseStatusRepository;

/** Asks the database for a trivial answer. The reason for a failure stays in the server log. */
@Repository
class JdbcDatabaseStatusRepository implements DatabaseStatusRepository {

    private static final Logger log = LoggerFactory.getLogger(JdbcDatabaseStatusRepository.class);

    private final JdbcClient jdbcClient;

    JdbcDatabaseStatusRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public boolean isReachable() {
        try {
            jdbcClient.sql("SELECT 1").query(Integer.class).single();
            return true;
        } catch (DataAccessException failure) {
            log.warn("The database cannot be reached", failure);
            return false;
        }
    }
}
