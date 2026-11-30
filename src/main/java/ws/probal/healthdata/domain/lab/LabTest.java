package ws.probal.healthdata.domain.lab;

/** A kind of laboratory test, identified by its LOINC code. */
public record LabTest(String loincCode, String name) {
}
