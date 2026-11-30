package ws.probal.healthdata.application.service;

import org.springframework.stereotype.Service;

import ws.probal.healthdata.application.repository.DatabaseStatusRepository;

/** Use case: is the system able to answer? Reads no patient data, so it checks no access. */
@Service
public class HealthService {

    private final DatabaseStatusRepository database;

    HealthService(DatabaseStatusRepository database) {
        this.database = database;
    }

    public boolean databaseReachable() {
        return database.isReachable();
    }
}
