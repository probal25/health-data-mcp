package ws.probal.healthdata.application.access;

import java.util.Objects;

/** Who is asking. Entry points supply it; real identities arrive with authentication. */
public record Caller(String id) {

    public Caller {
        Objects.requireNonNull(id, "id");
        if (id.isBlank()) {
            throw new IllegalArgumentException("id must not be blank");
        }
    }
}
