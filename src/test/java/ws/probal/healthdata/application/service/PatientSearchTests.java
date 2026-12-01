package ws.probal.healthdata.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import ws.probal.healthdata.domain.patient.Patient;
import ws.probal.healthdata.domain.query.Bounded;
import ws.probal.healthdata.support.RetrievalTest;

/** Matching, ordering and the limit of the patient search and the lab test list. */
class PatientSearchTests extends RetrievalTest {

    private static final LocalDate BORN = LocalDate.parse("1968-03-14");

    @Autowired
    PatientSearchService search;
    @Autowired
    LabTestCatalogService labTests;

    private void insert(int number, String givenName, String familyName) throws SQLException {
        patient().with("mrn", literal("SYN-%06d".formatted(number)))
                .with("given_name", literal(givenName))
                .with("family_name", literal(familyName))
                .insert(loader);
    }

    private Bounded<Patient> byName(String familyName) {
        return search.search(CALLER, Optional.empty(), Optional.of(familyName),
                Optional.of(BORN));
    }

    @Test
    void matchesTheWholeFamilyNameIgnoringCase() throws SQLException {
        insert(1, "Asha", "Testpatient");
        insert(2, "Ravi", "Testpatient-Other");

        assertThat(byName("tESTPATIENT").items()).extracting(Patient::mrn)
                .containsExactly("SYN-000001");
        assertThat(byName("Test").items()).isEmpty();
        assertThat(byName("Test%").items()).isEmpty();
        assertThat(byName("Testpatient ").items()).isEmpty();
    }

    @Test
    void listsAtMostTenByGivenNameAndSaysWhenMoreMatch() throws SQLException {
        for (int number = 1; number <= 10; number++) {
            insert(number, "Given%02d".formatted(20 - number), "Testpatient");
        }

        assertThat(byName("Testpatient").truncated()).isFalse();

        insert(11, "Aaron", "Testpatient");
        Bounded<Patient> found = byName("Testpatient");

        assertThat(found.truncated()).isTrue();
        assertThat(found.items()).hasSize(10).extracting(Patient::givenName)
                .startsWith("Aaron", "Given10").isSorted();
    }

    @Test
    void listsLabTestsByName() throws SQLException {
        labTest().insert(loader);
        labTest().with("loinc_code", "'2823-3'").with("test_name", "'Potassium'").insert(loader);
        labTest().with("loinc_code", "'2160-0'").with("test_name", "'Creatinine'").insert(loader);

        assertThat(labTests.list().items()).extracting(test -> test.name())
                .containsExactly("Creatinine", "Hemoglobin A1c", "Potassium");
        assertThat(labTests.list().truncated()).isFalse();
    }
}
