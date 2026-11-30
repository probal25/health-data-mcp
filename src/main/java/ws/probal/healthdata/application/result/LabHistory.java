package ws.probal.healthdata.application.result;

import java.util.Optional;

import ws.probal.healthdata.domain.lab.LabResult;
import ws.probal.healthdata.domain.lab.LabTest;
import ws.probal.healthdata.domain.query.Bounded;

/**
 * A patient's lab results.
 *
 * @param test the test that was asked for, or empty when results cover every test
 */
public record LabHistory(Optional<LabTest> test, Bounded<LabResult> results) {
}
