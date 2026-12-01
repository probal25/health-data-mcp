package ws.probal.healthdata.domain.access;

import java.util.Objects;

/** Which patients a search may look at. */
public sealed interface ReadScope {

    /** Every patient. */
    record Everyone() implements ReadScope {
    }

    /** Only the patients assigned to one caller. */
    record AssignedTo(String callerId) implements ReadScope {

        public AssignedTo {
            Objects.requireNonNull(callerId, "callerId");
        }
    }
}
