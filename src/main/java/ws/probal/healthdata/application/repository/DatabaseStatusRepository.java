package ws.probal.healthdata.application.repository;

/** Whether the database can be used at the moment. */
public interface DatabaseStatusRepository {

    /** Never throws for a database failure. */
    boolean isReachable();
}
