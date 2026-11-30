-- Rules that constraints cannot express.

-- Record timestamps. now() is the start time of the writing transaction.
CREATE FUNCTION set_updated_at() RETURNS trigger
    LANGUAGE plpgsql
    SET search_path = pg_catalog, pg_temp
AS $$
BEGIN
    NEW.updated_at := now();
    RETURN NEW;
END;
$$;

CREATE TRIGGER tr_patient_updated_at BEFORE UPDATE ON patient
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();
CREATE TRIGGER tr_encounter_updated_at BEFORE UPDATE ON encounter
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();
CREATE TRIGGER tr_admission_updated_at BEFORE UPDATE ON admission
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();
CREATE TRIGGER tr_diagnosis_code_updated_at BEFORE UPDATE ON diagnosis_code
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();
CREATE TRIGGER tr_diagnosis_updated_at BEFORE UPDATE ON diagnosis
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();
CREATE TRIGGER tr_lab_test_updated_at BEFORE UPDATE ON lab_test
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();
CREATE TRIGGER tr_lab_result_updated_at BEFORE UPDATE ON lab_result
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();
CREATE TRIGGER tr_drug_updated_at BEFORE UPDATE ON drug
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();
CREATE TRIGGER tr_medication_updated_at BEFORE UPDATE ON medication
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- A CHECK should not depend on the current date. "Today" is the date in UTC.
-- Infinite dates are left to ck_patient_date_of_birth_finite.
CREATE FUNCTION check_patient_date_of_birth() RETURNS trigger
    LANGUAGE plpgsql
    SET search_path = pg_catalog, pg_temp
AS $$
BEGIN
    IF isfinite(NEW.date_of_birth) AND NEW.date_of_birth > (now() AT TIME ZONE 'UTC')::date THEN
        RAISE EXCEPTION 'date_of_birth must not be in the future'
            USING ERRCODE = 'check_violation',
                  TABLE = 'patient',
                  CONSTRAINT = 'ck_patient_date_of_birth_not_future';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER tr_patient_date_of_birth
    BEFORE INSERT OR UPDATE OF date_of_birth ON patient
    FOR EACH ROW EXECUTE FUNCTION check_patient_date_of_birth();

-- Rules spanning encounter and admission. They run at commit, so one transaction can
-- change both tables, for example to discharge a patient.
CREATE FUNCTION check_admission_consistency() RETURNS trigger
    LANGUAGE plpgsql
    SET search_path = pg_catalog, pg_temp
AS $$
DECLARE
    current_encounter public.encounter%ROWTYPE;
    current_admission public.admission%ROWTYPE;
BEGIN
    -- With an older snapshot, a row committed by a concurrent transaction stays
    -- invisible even after the lock below, so the rules could be broken.
    IF current_setting('transaction_isolation') <> 'read committed' THEN
        RAISE EXCEPTION 'encounter and admission changes require READ COMMITTED isolation'
            USING ERRCODE = 'invalid_transaction_state',
                  TABLE = TG_TABLE_NAME,
                  CONSTRAINT = 'ck_admission_requires_read_committed';
    END IF;

    -- Serialises concurrent checks of one encounter. Read the current rows, not NEW,
    -- which may be out of date by commit time. FOR KEY SHARE would be too weak here.
    SELECT * INTO current_encounter
      FROM public.encounter
     WHERE encounter_id = NEW.encounter_id
       FOR NO KEY UPDATE;
    IF NOT FOUND THEN
        RETURN NULL;
    END IF;

    SELECT * INTO current_admission
      FROM public.admission
     WHERE encounter_id = NEW.encounter_id;
    IF NOT FOUND THEN
        RETURN NULL;
    END IF;

    IF current_encounter.encounter_class <> 'INPATIENT' THEN
        RAISE EXCEPTION 'encounter % has an admission but is not INPATIENT', NEW.encounter_id
            USING ERRCODE = 'check_violation',
                  TABLE = TG_TABLE_NAME,
                  CONSTRAINT = 'ck_admission_requires_inpatient_encounter';
    END IF;

    IF current_admission.admitted_at < current_encounter.started_at THEN
        RAISE EXCEPTION 'encounter %: admitted_at is before started_at', NEW.encounter_id
            USING ERRCODE = 'check_violation',
                  TABLE = TG_TABLE_NAME,
                  CONSTRAINT = 'ck_admission_admitted_after_encounter_start';
    END IF;

    IF current_admission.discharged_at IS DISTINCT FROM current_encounter.ended_at THEN
        RAISE EXCEPTION 'encounter %: discharged_at must equal ended_at', NEW.encounter_id
            USING ERRCODE = 'check_violation',
                  TABLE = TG_TABLE_NAME,
                  CONSTRAINT = 'ck_admission_discharge_matches_encounter_end';
    END IF;

    RETURN NULL;
END;
$$;

CREATE CONSTRAINT TRIGGER tr_admission_consistency
    AFTER INSERT OR UPDATE ON admission
    DEFERRABLE INITIALLY DEFERRED
    FOR EACH ROW EXECUTE FUNCTION check_admission_consistency();

-- A new encounter cannot have an admission yet, so only updates matter.
CREATE CONSTRAINT TRIGGER tr_encounter_admission_consistency
    AFTER UPDATE OF encounter_class, started_at, ended_at ON encounter
    DEFERRABLE INITIALLY DEFERRED
    FOR EACH ROW EXECUTE FUNCTION check_admission_consistency();
