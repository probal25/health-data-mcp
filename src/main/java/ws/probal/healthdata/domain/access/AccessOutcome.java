package ws.probal.healthdata.domain.access;

/** What was decided. Stored in the audit log by name. */
public enum AccessOutcome {
    /** The caller may read the patient. */
    ALLOWED,
    /** The caller may not read the patient. */
    DENIED,
    /** The caller was allowed, but there is no such patient. */
    NOT_FOUND,
    /** A search showed the caller no patient. */
    NO_MATCH
}
