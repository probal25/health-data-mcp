package ws.probal.healthdata.domain.query;

/** The largest number of records one list may return. */
public record ResultLimit(int value) {

    public static final int DEFAULT = 20;
    public static final int MAXIMUM = 100;

    public ResultLimit {
        if (value < 1 || value > MAXIMUM) {
            throw new InvalidRequestException("limit must be between 1 and " + MAXIMUM);
        }
    }

    /** The requested limit, or the default when none was requested. */
    public static ResultLimit of(Integer requested) {
        return new ResultLimit(requested == null ? DEFAULT : requested);
    }
}
