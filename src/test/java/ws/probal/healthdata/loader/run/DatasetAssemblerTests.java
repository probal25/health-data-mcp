package ws.probal.healthdata.loader.run;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

import ws.probal.healthdata.loader.model.SyntheticDataset;
import ws.probal.healthdata.loader.model.SyntheticPatient;
import ws.probal.healthdata.support.SyntheticData;

/** What is assembled, before any database is involved. */
class DatasetAssemblerTests {

    private final SyntheticDataset small =
            SyntheticData.assemble(SyntheticData.settings(DatasetSize.SMALL));

    @Test
    void theSameSettingsGiveTheSameDataset() {
        assertThat(SyntheticData.assemble(SyntheticData.settings(DatasetSize.SMALL)))
                .isEqualTo(small);
    }

    @Test
    void theSmallDatasetIsTheBeginningOfTheLargeOne() {
        List<SyntheticPatient> large =
                SyntheticData.assemble(SyntheticData.settings(DatasetSize.LARGE)).patients();

        assertThat(large.subList(0, small.patients().size())).isEqualTo(small.patients());
    }

    @Test
    void anotherSeedChangesOnlyTheGeneratedPatients() {
        List<SyntheticPatient> other = SyntheticData.assemble(new LoaderProperties(
                DatasetSize.SMALL, SyntheticData.AS_OF_DATE, 1)).patients();

        assertThat(other.subList(0, 15)).isEqualTo(small.patients().subList(0, 15));
        assertThat(other.subList(15, 50)).isNotEqualTo(small.patients().subList(15, 50));
    }

    @Test
    void medicalRecordNumbersAreSyntheticAndUnique() {
        Pattern synthetic = Pattern.compile("SYN-[0-9]{6}");

        assertThat(small.patients()).extracting(SyntheticPatient::mrn)
                .doesNotHaveDuplicates()
                .allMatch(mrn -> synthetic.matcher(mrn).matches());
    }

    @Test
    void aLaterAsOfDateMovesThePlannedEndOfActiveOrders() {
        LocalDate later = SyntheticData.AS_OF_DATE.plusYears(2);

        SyntheticDataset dataset = SyntheticData.assemble(
                new LoaderProperties(DatasetSize.SMALL, later, SyntheticData.SEED));

        assertThat(dataset.patients())
                .flatExtracting("encounters")
                .flatExtracting("orders")
                .extracting("endDate")
                .contains(later.plusYears(1));
    }

    @Test
    void anAsOfDateOutsideTheUsableRangeIsRejected() {
        Clock today = Clock.fixed(Instant.parse("2027-01-15T00:00:00Z"), ZoneOffset.UTC);
        DatasetAssembler assembler = new DatasetAssembler(today);

        for (String date : List.of("2026-11-29", "2027-01-16")) {
            assertThatThrownBy(() -> assembler.assemble(new LoaderProperties(DatasetSize.SMALL,
                    LocalDate.parse(date), SyntheticData.SEED)))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("as-of-date");
        }
        assertThat(assembler.assemble(new LoaderProperties(DatasetSize.SMALL,
                LocalDate.parse("2027-01-15"), SyntheticData.SEED)).patients()).hasSize(50);
    }
}
