-- Least privilege (architecture section 6.5). The roles come from docker/initdb/01-roles.sql.
-- Tables added later need their own grants. Neither role can read the Flyway history.

GRANT SELECT ON
    patient, encounter, admission, diagnosis_code, diagnosis,
    lab_test, lab_result, drug, medication
    TO healthdata_app;

-- No DELETE or TRUNCATE until the data loader is designed (milestone 6).
GRANT SELECT, INSERT, UPDATE ON
    patient, encounter, admission, diagnosis_code, diagnosis,
    lab_test, lab_result, drug, medication
    TO healthdata_loader;
