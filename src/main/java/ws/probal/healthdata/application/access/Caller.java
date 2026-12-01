package ws.probal.healthdata.application.access;

import java.util.Objects;
import java.util.UUID;

/**
 * Who is asking, and in which request. Entry points supply it; real identities arrive with
 * authentication.
 */
public record Caller(String id, UUID requestId) {

    public Caller {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(requestId, "requestId");
        if (id.isBlank()) {
            throw new IllegalArgumentException("id must not be blank");
        }
    }

    /** The caller of a new request. */
    public static Caller forNewRequest(String id) {
        return new Caller(id, UUID.randomUUID());
    }
}
