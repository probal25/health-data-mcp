-- Who may read which patient, and a record of every access decision (architecture section 6).

CREATE TABLE patient_assignment (
    caller_id   text        NOT NULL,
    patient_id  bigint      NOT NULL,
    assigned_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT pk_patient_assignment PRIMARY KEY (caller_id, patient_id),
    CONSTRAINT fk_patient_assignment_patient FOREIGN KEY (patient_id)
        REFERENCES patient (patient_id) ON DELETE RESTRICT,
    CONSTRAINT ck_patient_assignment_caller_not_blank CHECK (caller_id ~ '\S')
);

-- No reference to patient: a refused request may name a patient that does not exist.
CREATE TABLE access_audit (
    audit_id    bigint      GENERATED ALWAYS AS IDENTITY,
    occurred_at timestamptz NOT NULL DEFAULT now(),
    caller_id   text        NOT NULL,
    operation   text        NOT NULL,
    patient_id  bigint,
    outcome     text        NOT NULL,
    request_id  uuid        NOT NULL,
    CONSTRAINT pk_access_audit PRIMARY KEY (audit_id),
    CONSTRAINT ck_access_audit_caller_not_blank CHECK (caller_id ~ '\S'),
    CONSTRAINT ck_access_audit_operation_not_blank CHECK (operation ~ '\S'),
    CONSTRAINT ck_access_audit_outcome CHECK (outcome IN
        ('ALLOWED', 'DENIED', 'NOT_FOUND', 'NO_MATCH')),
    -- Only a search that returned nobody names no patient.
    CONSTRAINT ck_access_audit_patient CHECK ((outcome = 'NO_MATCH') = (patient_id IS NULL))
);

GRANT SELECT ON patient_assignment TO healthdata_app;
GRANT SELECT, INSERT ON patient_assignment TO healthdata_loader;

-- The one thing the application may write. It cannot read, change or delete entries.
GRANT INSERT ON access_audit TO healthdata_app;
