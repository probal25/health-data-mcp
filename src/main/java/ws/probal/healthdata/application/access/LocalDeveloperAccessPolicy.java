package ws.probal.healthdata.application.access;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import ws.probal.healthdata.domain.access.ReadScope;

/**
 * Allows every caller to read every synthetic patient. Acceptable only for a local
 * developer: the {@code http} profile replaces it, and the server must not be exposed on a
 * network without that profile.
 */
@Component
@Profile("!http")
class LocalDeveloperAccessPolicy implements AccessPolicy {

    @Override
    public boolean mayReadPatient(Caller caller, long patientId) {
        return true;
    }

    @Override
    public ReadScope searchScope(Caller caller) {
        return new ReadScope.Everyone();
    }
}
