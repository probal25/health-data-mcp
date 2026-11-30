package ws.probal.healthdata.domain.query;

/** The caller supplied a value that breaks a rule. The message is safe to show to the caller. */
public class InvalidRequestException extends RuntimeException {

    public InvalidRequestException(String message) {
        super(message);
    }
}
