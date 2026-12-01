package ws.probal.healthdata.mcp.response;

import ws.probal.healthdata.domain.lab.LabTest;

/** A kind of laboratory test. */
public record LabTestInfo(String loincCode, String name) {

    public static LabTestInfo from(LabTest test) {
        return new LabTestInfo(test.loincCode(), test.name());
    }
}
