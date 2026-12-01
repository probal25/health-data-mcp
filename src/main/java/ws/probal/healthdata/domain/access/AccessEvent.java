package ws.probal.healthdata.domain.access;

import java.util.Objects;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * One entry of the audit log. It holds no names, search terms or clinical values.
 *
 * @param patientId empty only when a search showed nobody
 * @param requestId shared by the entries of one request
 */
public record AccessEvent(String callerId, Operation operation, OptionalLong patientId,
        AccessOutcome outcome, UUID requestId) {

    public AccessEvent {
        Objects.requireNonNull(callerId, "callerId");
        Objects.requireNonNull(operation, "operation");
        Objects.requireNonNull(patientId, "patientId");
        Objects.requireNonNull(outcome, "outcome");
        Objects.requireNonNull(requestId, "requestId");
        if (patientId.isEmpty() != (outcome == AccessOutcome.NO_MATCH)) {
            throw new IllegalArgumentException("only NO_MATCH names no patient");
        }
    }
}
