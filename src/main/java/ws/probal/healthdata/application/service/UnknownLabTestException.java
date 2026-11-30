package ws.probal.healthdata.application.service;

/** No lab test has this LOINC code. Different from a known test with no results. */
public class UnknownLabTestException extends RuntimeException {

    public UnknownLabTestException(String loincCode) {
        super("Unknown lab test: " + loincCode);
    }
}
