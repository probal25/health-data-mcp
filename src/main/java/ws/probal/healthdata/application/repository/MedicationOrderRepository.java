package ws.probal.healthdata.application.repository;

import ws.probal.healthdata.domain.medication.MedicationOrder;
import ws.probal.healthdata.domain.query.Bounded;
import ws.probal.healthdata.domain.query.ResultLimit;

/** Reads a patient's medication orders. */
public interface MedicationOrderRepository {

    /** Newest first by order time. */
    Bounded<MedicationOrder> findByPatient(long patientId, ResultLimit limit);

    /** Orders recorded as active, newest first by order time. */
    Bounded<MedicationOrder> findActiveByPatient(long patientId, ResultLimit limit);
}
