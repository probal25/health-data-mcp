-- Tables with their keys and row rules (architecture sections 6.2 and 6.3).
-- A CHECK passes when its expression is NULL, so optional columns need no "IS NULL OR".
-- '\S' requires at least one character that is not white space.

-- Reference tables

CREATE TABLE diagnosis_code (
    diagnosis_code text        NOT NULL,
    description    text        NOT NULL,
    created_at     timestamptz NOT NULL DEFAULT now(),
    updated_at     timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT pk_diagnosis_code PRIMARY KEY (diagnosis_code),
    CONSTRAINT ck_diagnosis_code_code_not_blank CHECK (diagnosis_code ~ '\S'),
    CONSTRAINT ck_diagnosis_code_description_not_blank CHECK (description ~ '\S')
);

CREATE TABLE lab_test (
    lab_test_id  bigint      GENERATED ALWAYS AS IDENTITY,
    loinc_code   text        NOT NULL,
    test_name    text        NOT NULL,
    default_unit text,
    created_at   timestamptz NOT NULL DEFAULT now(),
    updated_at   timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT pk_lab_test PRIMARY KEY (lab_test_id),
    CONSTRAINT uq_lab_test_loinc_code UNIQUE (loinc_code),
    CONSTRAINT ck_lab_test_loinc_code_not_blank CHECK (loinc_code ~ '\S'),
    CONSTRAINT ck_lab_test_test_name_not_blank CHECK (test_name ~ '\S'),
    CONSTRAINT ck_lab_test_default_unit_not_blank CHECK (default_unit ~ '\S')
);

CREATE TABLE drug (
    drug_id      bigint      GENERATED ALWAYS AS IDENTITY,
    generic_name text        NOT NULL,
    strength     text        NOT NULL,
    dosage_form  text        NOT NULL,
    rxnorm_code  text,
    created_at   timestamptz NOT NULL DEFAULT now(),
    updated_at   timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT pk_drug PRIMARY KEY (drug_id),
    CONSTRAINT uq_drug_rxnorm_code UNIQUE (rxnorm_code),
    CONSTRAINT ck_drug_generic_name_not_blank CHECK (generic_name ~ '\S'),
    CONSTRAINT ck_drug_strength_not_blank CHECK (strength ~ '\S'),
    CONSTRAINT ck_drug_dosage_form_not_blank CHECK (dosage_form ~ '\S'),
    CONSTRAINT ck_drug_rxnorm_code_not_blank CHECK (rxnorm_code ~ '\S')
);

-- Clinical tables

CREATE TABLE patient (
    patient_id    bigint      GENERATED ALWAYS AS IDENTITY,
    mrn           text        NOT NULL,
    given_name    text        NOT NULL,
    family_name   text        NOT NULL,
    date_of_birth date        NOT NULL,
    sex_at_birth  text        NOT NULL,
    created_at    timestamptz NOT NULL DEFAULT now(),
    updated_at    timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT pk_patient PRIMARY KEY (patient_id),
    CONSTRAINT uq_patient_mrn UNIQUE (mrn),
    CONSTRAINT ck_patient_mrn_format CHECK (mrn ~ '^SYN-[0-9]{6}$'),
    CONSTRAINT ck_patient_given_name_not_blank CHECK (given_name ~ '\S'),
    CONSTRAINT ck_patient_family_name_not_blank CHECK (family_name ~ '\S'),
    CONSTRAINT ck_patient_date_of_birth_finite CHECK (isfinite(date_of_birth)),
    -- "Not in the future" depends on the current date, so a trigger enforces it (V3).
    CONSTRAINT ck_patient_date_of_birth_min CHECK (date_of_birth >= DATE '1900-01-01'),
    CONSTRAINT ck_patient_sex_at_birth CHECK (sex_at_birth IN ('FEMALE', 'MALE', 'UNKNOWN'))
);

CREATE TABLE encounter (
    encounter_id    bigint      GENERATED ALWAYS AS IDENTITY,
    patient_id      bigint      NOT NULL,
    encounter_class text        NOT NULL,
    started_at      timestamptz NOT NULL,
    ended_at        timestamptz,
    reason          text,
    created_at      timestamptz NOT NULL DEFAULT now(),
    updated_at      timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT pk_encounter PRIMARY KEY (encounter_id),
    CONSTRAINT fk_encounter_patient FOREIGN KEY (patient_id)
        REFERENCES patient (patient_id) ON DELETE RESTRICT,
    CONSTRAINT ck_encounter_class
        CHECK (encounter_class IN ('OUTPATIENT', 'EMERGENCY', 'INPATIENT')),
    CONSTRAINT ck_encounter_started_at_finite CHECK (isfinite(started_at)),
    CONSTRAINT ck_encounter_ended_at_finite CHECK (isfinite(ended_at)),
    CONSTRAINT ck_encounter_period CHECK (ended_at >= started_at),
    -- An empty time range overlaps nothing and would escape the inpatient overlap rule.
    CONSTRAINT ck_encounter_inpatient_duration
        CHECK (encounter_class <> 'INPATIENT' OR ended_at > started_at),
    CONSTRAINT ck_encounter_reason_not_blank CHECK (reason ~ '\S')
);

CREATE TABLE admission (
    encounter_id          bigint      NOT NULL,
    admission_type        text        NOT NULL,
    admission_source      text        NOT NULL,
    ward                  text        NOT NULL,
    admitted_at           timestamptz NOT NULL,
    discharged_at         timestamptz,
    discharge_disposition text,
    created_at            timestamptz NOT NULL DEFAULT now(),
    updated_at            timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT pk_admission PRIMARY KEY (encounter_id),
    CONSTRAINT fk_admission_encounter FOREIGN KEY (encounter_id)
        REFERENCES encounter (encounter_id) ON DELETE RESTRICT,
    CONSTRAINT ck_admission_type CHECK (admission_type IN ('ELECTIVE', 'URGENT', 'EMERGENCY')),
    CONSTRAINT ck_admission_source
        CHECK (admission_source IN ('HOME', 'EMERGENCY_DEPT', 'TRANSFER')),
    CONSTRAINT ck_admission_ward_not_blank CHECK (ward ~ '\S'),
    CONSTRAINT ck_admission_admitted_at_finite CHECK (isfinite(admitted_at)),
    CONSTRAINT ck_admission_discharged_at_finite CHECK (isfinite(discharged_at)),
    CONSTRAINT ck_admission_period CHECK (discharged_at >= admitted_at),
    CONSTRAINT ck_admission_discharge_disposition
        CHECK (discharge_disposition IN ('HOME', 'TRANSFER', 'REHAB', 'DECEASED')),
    CONSTRAINT ck_admission_discharge_complete
        CHECK ((discharged_at IS NULL) = (discharge_disposition IS NULL))
);

CREATE TABLE diagnosis (
    diagnosis_id   bigint      GENERATED ALWAYS AS IDENTITY,
    encounter_id   bigint      NOT NULL,
    diagnosis_code text        NOT NULL,
    diagnosis_role text        NOT NULL,
    recorded_at    timestamptz NOT NULL,
    created_at     timestamptz NOT NULL DEFAULT now(),
    updated_at     timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT pk_diagnosis PRIMARY KEY (diagnosis_id),
    CONSTRAINT fk_diagnosis_encounter FOREIGN KEY (encounter_id)
        REFERENCES encounter (encounter_id) ON DELETE RESTRICT,
    CONSTRAINT fk_diagnosis_diagnosis_code FOREIGN KEY (diagnosis_code)
        REFERENCES diagnosis_code (diagnosis_code) ON DELETE RESTRICT,
    CONSTRAINT uq_diagnosis_encounter_code UNIQUE (encounter_id, diagnosis_code),
    CONSTRAINT ck_diagnosis_role CHECK (diagnosis_role IN ('PRIMARY', 'SECONDARY')),
    CONSTRAINT ck_diagnosis_recorded_at_finite CHECK (isfinite(recorded_at))
);

CREATE TABLE lab_result (
    lab_result_id  bigint      GENERATED ALWAYS AS IDENTITY,
    encounter_id   bigint      NOT NULL,
    lab_test_id    bigint      NOT NULL,
    status         text        NOT NULL,
    value_numeric  numeric,
    value_text     text,
    result_unit    text,
    reference_low  numeric,
    reference_high numeric,
    abnormal_flag  text,
    collected_at   timestamptz NOT NULL,
    resulted_at    timestamptz,
    created_at     timestamptz NOT NULL DEFAULT now(),
    updated_at     timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT pk_lab_result PRIMARY KEY (lab_result_id),
    CONSTRAINT fk_lab_result_encounter FOREIGN KEY (encounter_id)
        REFERENCES encounter (encounter_id) ON DELETE RESTRICT,
    CONSTRAINT fk_lab_result_lab_test FOREIGN KEY (lab_test_id)
        REFERENCES lab_test (lab_test_id) ON DELETE RESTRICT,
    CONSTRAINT ck_lab_result_status
        CHECK (status IN ('PENDING', 'FINAL', 'CORRECTED', 'CANCELLED')),
    CONSTRAINT ck_lab_result_value_matches_status
        CHECK (num_nonnulls(value_numeric, value_text)
               = CASE WHEN status IN ('FINAL', 'CORRECTED') THEN 1 ELSE 0 END),
    CONSTRAINT ck_lab_result_resulted_at_matches_status
        CHECK ((resulted_at IS NOT NULL) = (status IN ('FINAL', 'CORRECTED'))),
    CONSTRAINT ck_lab_result_collected_at_finite CHECK (isfinite(collected_at)),
    CONSTRAINT ck_lab_result_resulted_at_finite CHECK (isfinite(resulted_at)),
    CONSTRAINT ck_lab_result_period CHECK (resulted_at >= collected_at),
    CONSTRAINT ck_lab_result_value_text_not_blank CHECK (value_text ~ '\S'),
    CONSTRAINT ck_lab_result_unit_not_blank CHECK (result_unit ~ '\S'),
    CONSTRAINT ck_lab_result_unit_matches_value
        CHECK ((result_unit IS NOT NULL) = (value_numeric IS NOT NULL)),
    -- numeric accepts NaN and infinity, and NaN sorts above every number.
    CONSTRAINT ck_lab_result_value_numeric_finite
        CHECK (value_numeric NOT IN ('NaN', 'Infinity', '-Infinity')),
    CONSTRAINT ck_lab_result_reference_low_finite
        CHECK (reference_low NOT IN ('NaN', 'Infinity', '-Infinity')),
    CONSTRAINT ck_lab_result_reference_high_finite
        CHECK (reference_high NOT IN ('NaN', 'Infinity', '-Infinity')),
    CONSTRAINT ck_lab_result_reference_needs_numeric
        CHECK (value_numeric IS NOT NULL OR num_nonnulls(reference_low, reference_high) = 0),
    CONSTRAINT ck_lab_result_reference_order CHECK (reference_low <= reference_high),
    CONSTRAINT ck_lab_result_flag CHECK (abnormal_flag IN ('N', 'L', 'H', 'LL', 'HH', 'A')),
    CONSTRAINT ck_lab_result_flag_needs_result
        CHECK (abnormal_flag IS NULL OR status IN ('FINAL', 'CORRECTED')),
    CONSTRAINT ck_lab_result_flag_needs_numeric
        CHECK (abnormal_flag NOT IN ('L', 'H', 'LL', 'HH') OR value_numeric IS NOT NULL),
    CONSTRAINT ck_lab_result_flag_needs_text
        CHECK (abnormal_flag <> 'A' OR value_text IS NOT NULL)
);

CREATE TABLE medication (
    medication_id bigint      GENERATED ALWAYS AS IDENTITY,
    encounter_id  bigint      NOT NULL,
    drug_id       bigint      NOT NULL,
    dose_amount   numeric     NOT NULL,
    dose_unit     text        NOT NULL,
    route         text        NOT NULL,
    frequency     text        NOT NULL,
    status        text        NOT NULL,
    ordered_at    timestamptz NOT NULL,
    start_date    date        NOT NULL,
    end_date      date,
    created_at    timestamptz NOT NULL DEFAULT now(),
    updated_at    timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT pk_medication PRIMARY KEY (medication_id),
    CONSTRAINT fk_medication_encounter FOREIGN KEY (encounter_id)
        REFERENCES encounter (encounter_id) ON DELETE RESTRICT,
    CONSTRAINT fk_medication_drug FOREIGN KEY (drug_id)
        REFERENCES drug (drug_id) ON DELETE RESTRICT,
    CONSTRAINT ck_medication_dose_amount
        CHECK (dose_amount > 0 AND dose_amount NOT IN ('NaN', 'Infinity')),
    CONSTRAINT ck_medication_dose_unit_not_blank CHECK (dose_unit ~ '\S'),
    CONSTRAINT ck_medication_route_not_blank CHECK (route ~ '\S'),
    CONSTRAINT ck_medication_frequency_not_blank CHECK (frequency ~ '\S'),
    CONSTRAINT ck_medication_status CHECK (status IN ('ACTIVE', 'COMPLETED', 'STOPPED')),
    CONSTRAINT ck_medication_ordered_at_finite CHECK (isfinite(ordered_at)),
    CONSTRAINT ck_medication_start_date_finite CHECK (isfinite(start_date)),
    CONSTRAINT ck_medication_end_date_finite CHECK (isfinite(end_date)),
    CONSTRAINT ck_medication_period CHECK (end_date >= start_date),
    CONSTRAINT ck_medication_end_date_required
        CHECK (status = 'ACTIVE' OR end_date IS NOT NULL)
);
