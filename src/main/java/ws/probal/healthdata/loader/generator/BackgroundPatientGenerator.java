package ws.probal.healthdata.loader.generator;

import java.time.LocalDate;
import java.util.List;

import ws.probal.healthdata.domain.patient.SexAtBirth;
import ws.probal.healthdata.loader.catalog.FakeNames;
import ws.probal.healthdata.loader.model.SyntheticPatient;

/**
 * Generated adults who add volume and variety. A patient depends only on the seed, the "as
 * of" date, their number and the density, so generating more patients changes none of them.
 */
public final class BackgroundPatientGenerator {

    /** Numbers below this are reserved for scenario patients. */
    private static final int FIRST_MRN_NUMBER = 101;

    private final long seed;
    private final LocalDate asOfDate;

    public BackgroundPatientGenerator(long seed, LocalDate asOfDate) {
        this.seed = seed;
        this.asOfDate = asOfDate;
    }

    /**
     * @param index counts background patients from zero
     */
    public SyntheticPatient generate(int index, HistoryDensity density) {
        int number = FIRST_MRN_NUMBER + index;
        SeededChoices choices = new SeededChoices(seed, number);
        String givenName = choices.oneOf(FakeNames.GIVEN);
        String familyName = choices.oneOf(FakeNames.FAMILY);
        LocalDate dateOfBirth = asOfDate.minusYears(choices.between(23, 90))
                .minusDays(choices.between(0, 364));
        SexAtBirth sex = choices.chance(2) ? SexAtBirth.UNKNOWN
                : choices.oneOf(List.of(SexAtBirth.FEMALE, SexAtBirth.MALE));
        return new SyntheticPatient("SYN-%06d".formatted(number), givenName, familyName,
                dateOfBirth, sex, new HistoryGenerator(choices, asOfDate).generate(density));
    }
}
