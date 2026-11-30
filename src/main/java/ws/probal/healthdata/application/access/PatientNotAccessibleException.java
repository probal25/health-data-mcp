package ws.probal.healthdata.application.access;

/**
 * The patient does not exist or the caller may not read them. Both cases share one
 * message, so a caller cannot discover which patients exist.
 */
public class PatientNotAccessibleException extends RuntimeException {

    public PatientNotAccessibleException() {
        super("Patient not found or not accessible");
    }
}
