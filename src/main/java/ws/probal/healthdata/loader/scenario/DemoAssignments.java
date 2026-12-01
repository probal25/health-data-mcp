package ws.probal.healthdata.loader.scenario;

import java.util.List;
import java.util.stream.IntStream;

import ws.probal.healthdata.loader.model.SyntheticAssignment;

/**
 * Which demonstration users may read which scenario patients. Generated patients are
 * assigned to nobody, and {@link #NO_PATIENTS} has no assignment at all.
 */
public final class DemoAssignments {

    public static final String FIRST_CLINICIAN = "clinician-a";
    public static final String SECOND_CLINICIAN = "clinician-b";
    public static final String NO_PATIENTS = "clinician-none";

    private DemoAssignments() {
    }

    /** SYN-000001 to SYN-000008 for the first user, SYN-000009 to SYN-000015 for the second. */
    public static List<SyntheticAssignment> all() {
        return IntStream.rangeClosed(1, 15)
                .mapToObj(number -> new SyntheticAssignment(
                        number <= 8 ? FIRST_CLINICIAN : SECOND_CLINICIAN,
                        "SYN-%06d".formatted(number)))
                .toList();
    }
}
