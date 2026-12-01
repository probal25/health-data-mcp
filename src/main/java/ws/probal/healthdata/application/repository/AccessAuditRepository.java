package ws.probal.healthdata.application.repository;

import java.util.List;

import ws.probal.healthdata.domain.access.AccessEvent;

/** Appends to the audit log. The application cannot read it. */
public interface AccessAuditRepository {

    /**
     * Stores all the entries or none. They stay stored even when the surrounding work fails.
     */
    void record(List<AccessEvent> events);
}
