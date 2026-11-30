package ws.probal.healthdata.persistence.health;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Fails startup early when the database cannot be reached. */
@Component
class DatabaseConnectionCheck implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DatabaseConnectionCheck.class);

    private final JdbcClient jdbcClient;

    DatabaseConnectionCheck(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public void run(ApplicationArguments args) {
        String version = jdbcClient.sql("SHOW server_version").query(String.class).single();
        log.info("Connected to PostgreSQL {}", version);
    }
}
