package ws.probal.healthdata.loader.run;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import ws.probal.healthdata.domain.encounter.AdmissionSource;
import ws.probal.healthdata.domain.encounter.AdmissionType;
import ws.probal.healthdata.domain.patient.SexAtBirth;
import ws.probal.healthdata.loader.model.SyntheticDataset;
import ws.probal.healthdata.loader.model.SyntheticEncounter;
import ws.probal.healthdata.loader.model.SyntheticPatient;
import ws.probal.healthdata.loader.writer.TargetDatabase;
import ws.probal.healthdata.support.DatabaseTest;
import ws.probal.healthdata.support.SyntheticData;
import ws.probal.healthdata.support.TestPostgres;

/** Loading: complete or not at all, only into an empty database, and repeatable. */
class SyntheticDataLoaderTests extends DatabaseTest {

    @Test
    void writesWhatItReports() throws SQLException {
        Map<String, Integer> written = SyntheticData.load(loader, DatasetSize.SMALL);

        assertThat(written).containsOnlyKeys(TargetDatabase.TABLES);
        for (String table : TargetDatabase.TABLES) {
            assertThat(rows(table)).as(table).isEqualTo(written.get(table).longValue());
        }
        assertThat(written).containsEntry("patient", 50);
    }

    @Test
    void assignsTheScenarioPatientsToTheDemonstrationUsers() throws SQLException {
        SyntheticData.load(loader, DatasetSize.SMALL);

        assertThat(queryString(loader, """
                SELECT string_agg(line, '; ' ORDER BY line)
                  FROM (SELECT concat_ws(' ', a.caller_id, min(p.mrn), max(p.mrn), count(*))
                                   AS line
                          FROM patient_assignment a
                          JOIN patient p USING (patient_id)
                         GROUP BY a.caller_id) assigned
                """)).isEqualTo("clinician-a SYN-000001 SYN-000008 8; "
                + "clinician-b SYN-000009 SYN-000015 7");
    }

    @Test
    void theLargeDatasetHasEnoughAdmissionsForQueryPlans() {
        Map<String, Integer> written = SyntheticData.load(loader, DatasetSize.LARGE);

        assertThat(written).containsEntry("patient", 2000);
        assertThat(written.get("admission")).isBetween(9_000, 12_000);
    }

    @Test
    void twoLoadsGiveTheSameContent() throws SQLException {
        SyntheticData.load(loader, DatasetSize.SMALL);
        Map<String, String> first = contents();
        try (Connection owner = connect(TestPostgres.OWNER)) {
            execute(owner, "TRUNCATE " + TABLES + " RESTART IDENTITY CASCADE");
        }

        SyntheticData.load(loader, DatasetSize.SMALL);

        assertThat(contents()).isEqualTo(first);
    }

    @Test
    void identitySequencesAreLeftReadyForLaterRows() throws SQLException {
        SyntheticData.load(loader, DatasetSize.SMALL);

        long id = patient().with("mrn", "'SYN-999999'").insertReturning(loader, "patient_id");

        assertThat(id).isEqualTo(51);
    }

    @Test
    void aSecondLoadIsRefusedAndChangesNothing() throws SQLException {
        SyntheticData.load(loader, DatasetSize.SMALL);
        Map<String, String> before = contents();

        assertThatThrownBy(() -> SyntheticData.load(loader, DatasetSize.SMALL))
                .isInstanceOf(DatabaseNotEmptyException.class)
                .hasMessageContaining("patient");
        assertThat(contents()).isEqualTo(before);
    }

    @Test
    void anyExistingRowStopsALoad() throws SQLException {
        drug().insert(loader);

        assertThatThrownBy(() -> SyntheticData.load(loader, DatasetSize.SMALL))
                .isInstanceOf(DatabaseNotEmptyException.class)
                .hasMessageContaining("drug");
        assertThat(rows("patient")).isZero();
    }

    /** The admission rules are checked at commit, after every row has been inserted. */
    @Test
    void aRowRejectedAtCommitLeavesNothingBehind() throws SQLException {
        SyntheticDataset valid = SyntheticData.assemble(SyntheticData.settings(DatasetSize.SMALL));
        List<SyntheticPatient> patients = new ArrayList<>(valid.patients());
        patients.add(patientWithAnAdmissionOnAnOutpatientEncounter());
        SyntheticDataset invalid = new SyntheticDataset(valid.diagnosisCodes(), valid.labTests(),
                valid.drugs(), patients, valid.assignments());

        assertThatThrownBy(() -> SyntheticData.load(loader, invalid))
                .hasStackTraceContaining("is not INPATIENT");

        for (String table : TargetDatabase.TABLES) {
            assertThat(rows(table)).as(table).isZero();
        }
        SyntheticData.load(loader, valid);
        assertThat(rows("patient")).isEqualTo(50);
    }

    private static SyntheticPatient patientWithAnAdmissionOnAnOutpatientEncounter() {
        var start = SyntheticData.AS_OF_DATE.minusDays(2).atStartOfDay()
                .toInstant(ZoneOffset.UTC);
        var encounter = SyntheticEncounter.outpatient(start, null, null)
                .admission(AdmissionType.URGENT, AdmissionSource.HOME, "Ward", start, null)
                .build();
        return new SyntheticPatient("SYN-900000", "Ana", "Madeup",
                SyntheticData.AS_OF_DATE.minusYears(30), SexAtBirth.FEMALE, List.of(encounter));
    }

    private long rows(String table) throws SQLException {
        return queryLong(loader, "SELECT count(*) FROM " + table);
    }

    /** A digest of every table without the record timestamps. */
    private Map<String, String> contents() throws SQLException {
        var digests = new LinkedHashMap<String, String>();
        for (String table : TargetDatabase.TABLES) {
            digests.put(table, queryString(loader, """
                    SELECT md5(string_agg(line, ',' ORDER BY line))
                      FROM (SELECT (to_jsonb(t) - 'created_at' - 'updated_at' - 'assigned_at')::text
                                       AS line
                              FROM %s t) lines
                    """.formatted(table)));
        }
        return digests;
    }
}
