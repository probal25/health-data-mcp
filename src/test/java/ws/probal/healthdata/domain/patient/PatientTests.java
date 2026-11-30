package ws.probal.healthdata.domain.patient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PatientTests {

    @ParameterizedTest
    @CsvSource({
            "1968-03-14, 1968-03-14, 0",
            "1968-03-14, 2026-03-13, 57",
            "1968-03-14, 2026-03-14, 58",
            "2000-02-29, 2001-02-28, 0",
            "2000-02-29, 2001-03-01, 1",
            "2000-02-29, 2004-02-29, 4"})
    void ageCountsCompletedYears(LocalDate born, LocalDate on, int expected) {
        Patient patient = new Patient(1, "SYN-000001", "Asha", "Testpatient", born,
                SexAtBirth.FEMALE);

        assertThat(patient.ageOn(on)).isEqualTo(expected);
    }

    @Test
    void ageBeforeBirthIsRejected() {
        Patient patient = new Patient(1, "SYN-000001", "Asha", "Testpatient",
                LocalDate.parse("2000-01-02"), SexAtBirth.FEMALE);

        assertThatThrownBy(() -> patient.ageOn(LocalDate.parse("2000-01-01")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
