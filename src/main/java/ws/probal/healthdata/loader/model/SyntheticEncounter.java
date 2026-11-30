package ws.probal.healthdata.loader.model;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import ws.probal.healthdata.domain.diagnosis.DiagnosisRole;
import ws.probal.healthdata.domain.encounter.AdmissionSource;
import ws.probal.healthdata.domain.encounter.AdmissionType;
import ws.probal.healthdata.domain.encounter.DischargeDisposition;
import ws.probal.healthdata.domain.encounter.EncounterClass;

/**
 * One encounter with everything recorded in it.
 *
 * @param endedAt   {@code null} while open
 * @param reason    optional
 * @param admission optional
 */
public record SyntheticEncounter(
        EncounterClass encounterClass,
        Instant startedAt,
        Instant endedAt,
        String reason,
        SyntheticAdmission admission,
        List<SyntheticDiagnosis> diagnoses,
        List<SyntheticLabResult> labResults,
        List<SyntheticOrder> orders) {

    public SyntheticEncounter {
        diagnoses = List.copyOf(diagnoses);
        labResults = List.copyOf(labResults);
        orders = List.copyOf(orders);
    }

    public static Builder outpatient(Instant startedAt, Instant endedAt, String reason) {
        return new Builder(EncounterClass.OUTPATIENT, startedAt, endedAt, reason);
    }

    public static Builder emergency(Instant startedAt, Instant endedAt, String reason) {
        return new Builder(EncounterClass.EMERGENCY, startedAt, endedAt, reason);
    }

    public static Builder inpatient(Instant startedAt, Instant endedAt, String reason) {
        return new Builder(EncounterClass.INPATIENT, startedAt, endedAt, reason);
    }

    /** Collects the records of one encounter. */
    public static final class Builder {

        private final EncounterClass encounterClass;
        private final Instant startedAt;
        private final Instant endedAt;
        private final String reason;
        private SyntheticAdmission admission;
        private final List<SyntheticDiagnosis> diagnoses = new ArrayList<>();
        private final List<SyntheticLabResult> labResults = new ArrayList<>();
        private final List<SyntheticOrder> orders = new ArrayList<>();

        private Builder(EncounterClass encounterClass, Instant startedAt, Instant endedAt,
                String reason) {
            this.encounterClass = encounterClass;
            this.startedAt = startedAt;
            this.endedAt = endedAt;
            this.reason = reason;
        }

        /**
         * Adds the inpatient stay. It is discharged when the encounter ends.
         *
         * @param disposition {@code null} exactly when the encounter is still open
         */
        public Builder admission(AdmissionType type, AdmissionSource source, String ward,
                Instant admittedAt, DischargeDisposition disposition) {
            admission = new SyntheticAdmission(type, source, ward, admittedAt, endedAt,
                    disposition);
            return this;
        }

        public Builder primary(String code, Instant recordedAt) {
            diagnoses.add(new SyntheticDiagnosis(code, DiagnosisRole.PRIMARY, recordedAt));
            return this;
        }

        public Builder secondary(String code, Instant recordedAt) {
            diagnoses.add(new SyntheticDiagnosis(code, DiagnosisRole.SECONDARY, recordedAt));
            return this;
        }

        public Builder result(SyntheticLabResult result) {
            labResults.add(result);
            return this;
        }

        public Builder order(SyntheticOrder order) {
            orders.add(order);
            return this;
        }

        public SyntheticEncounter build() {
            return new SyntheticEncounter(encounterClass, startedAt, endedAt, reason, admission,
                    diagnoses, labResults, orders);
        }
    }
}
