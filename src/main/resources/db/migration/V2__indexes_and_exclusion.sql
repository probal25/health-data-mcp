-- Rules across rows, and the approved indexes (architecture sections 6.3 and 6.4).

-- Lets a GiST index compare patient_id with "=". Trusted, so no superuser is needed.
CREATE EXTENSION IF NOT EXISTS btree_gist;

-- Back-to-back stays are allowed. A stay without an end blocks every later one.
ALTER TABLE encounter
    ADD CONSTRAINT ex_encounter_inpatient_overlap
    EXCLUDE USING gist (patient_id WITH =, tstzrange(started_at, ended_at, '[)') WITH &&)
    WHERE (encounter_class = 'INPATIENT');

CREATE UNIQUE INDEX uq_diagnosis_primary_per_encounter
    ON diagnosis (encounter_id) WHERE diagnosis_role = 'PRIMARY';

CREATE UNIQUE INDEX uq_drug_product
    ON drug (lower(generic_name), lower(strength), lower(dosage_form));

CREATE INDEX ix_encounter_patient_started ON encounter (patient_id, started_at DESC);
CREATE INDEX ix_lab_result_encounter_collected ON lab_result (encounter_id, collected_at DESC);
CREATE INDEX ix_medication_encounter ON medication (encounter_id);
