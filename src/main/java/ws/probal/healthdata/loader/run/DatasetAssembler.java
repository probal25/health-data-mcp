package ws.probal.healthdata.loader.run;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import ws.probal.healthdata.loader.catalog.ReferenceCatalog;
import ws.probal.healthdata.loader.generator.BackgroundPatientGenerator;
import ws.probal.healthdata.loader.generator.HistoryDensity;
import ws.probal.healthdata.loader.model.SyntheticDataset;
import ws.probal.healthdata.loader.model.SyntheticPatient;
import ws.probal.healthdata.loader.scenario.DemoAssignments;
import ws.probal.healthdata.loader.scenario.ScenarioPatients;

/**
 * Combines the reference data, the scenario patients and generated patients. The small
 * dataset is the beginning of the large one; the large one adds patients with dense
 * histories.
 */
public final class DatasetAssembler {

    private final Clock clock;

    public DatasetAssembler(Clock clock) {
        this.clock = clock;
    }

    public SyntheticDataset assemble(LoaderProperties settings) {
        LocalDate asOfDate = settings.asOfDate();
        requireUsable(asOfDate);

        List<SyntheticPatient> patients = new ArrayList<>(ScenarioPatients.all(asOfDate));
        int typical = DatasetSize.SMALL.patients() - patients.size();
        int generated = settings.size().patients() - patients.size();
        BackgroundPatientGenerator generator =
                new BackgroundPatientGenerator(settings.seed(), asOfDate);
        for (int index = 0; index < generated; index++) {
            patients.add(generator.generate(index,
                    index < typical ? HistoryDensity.TYPICAL : HistoryDensity.DENSE));
        }
        return new SyntheticDataset(ReferenceCatalog.DIAGNOSIS_CODES, ReferenceCatalog.LAB_TESTS,
                ReferenceCatalog.DRUGS, patients, DemoAssignments.all());
    }

    private void requireUsable(LocalDate asOfDate) {
        LocalDate today = LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC);
        if (asOfDate.isBefore(ScenarioPatients.EARLIEST_AS_OF_DATE) || asOfDate.isAfter(today)) {
            throw new IllegalArgumentException("healthdata.synthetic.as-of-date must be from "
                    + ScenarioPatients.EARLIEST_AS_OF_DATE + " to today (" + today
                    + " UTC), but was " + asOfDate);
        }
    }
}
