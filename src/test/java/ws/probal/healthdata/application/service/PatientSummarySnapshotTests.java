package ws.probal.healthdata.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;

import java.sql.SQLException;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import ws.probal.healthdata.application.repository.EncounterRepository;
import ws.probal.healthdata.application.result.PatientSummary;
import ws.probal.healthdata.support.RetrievalTest;

/** A write committed while a summary is being assembled must not appear in part of it. */
class PatientSummarySnapshotTests extends RetrievalTest {

    @Autowired
    PatientSummaryService summaries;

    @MockitoSpyBean
    EncounterRepository encounters;

    @Test
    void summaryComesFromOneSnapshot() throws SQLException {
        long patientId = patient().insertReturning(loader, "patient_id");
        long drugId = drug().insertReturning(loader, "drug_id");
        diagnosisCode().insert(loader);
        long encounterId = encounter(patientId).insertReturning(loader, "encounter_id");

        // Runs after the summary has started reading and before it reads these two tables.
        doAnswer(invocation -> {
            diagnosis(encounterId).insert(loader);
            medication(encounterId, drugId).insert(loader);
            return invocation.callRealMethod();
        }).when(encounters).findByPatient(anyLong(), any());

        PatientSummary during = summaries.summarise(CALLER, patientId);

        assertThat(during.recentDiagnoses().items()).isEmpty();
        assertThat(during.activeMedicationOrders().items()).isEmpty();
        assertThat(queryLong(loader, "SELECT count(*) FROM diagnosis")).isOne();
        assertThat(queryLong(loader, "SELECT count(*) FROM medication")).isOne();
    }
}
