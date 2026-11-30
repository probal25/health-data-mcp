package ws.probal.healthdata.application.access;

import org.springframework.stereotype.Component;

/**
 * Allows every caller to read every synthetic patient. Acceptable only for a local
 * developer: the server must not be exposed on a network while this policy is in use.
 */
@Component
class LocalDeveloperAccessPolicy implements AccessPolicy {

    @Override
    public boolean mayReadPatient(Caller caller, long patientId) {
        return true;
    }
}
