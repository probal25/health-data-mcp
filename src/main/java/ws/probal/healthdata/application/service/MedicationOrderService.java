package ws.probal.healthdata.application.service;

import org.springframework.stereotype.Service;

import ws.probal.healthdata.application.access.Caller;
import ws.probal.healthdata.application.access.PatientAccess;
import ws.probal.healthdata.application.repository.MedicationOrderRepository;
import ws.probal.healthdata.domain.access.Operation;
import ws.probal.healthdata.domain.medication.MedicationOrder;
import ws.probal.healthdata.domain.query.Bounded;
import ws.probal.healthdata.domain.query.ResultLimit;

/** Use case: a patient's medication order history. */
@Service
public class MedicationOrderService {

    private final PatientAccess access;
    private final MedicationOrderRepository orders;

    MedicationOrderService(PatientAccess access, MedicationOrderRepository orders) {
        this.access = access;
        this.orders = orders;
    }

    /** Orders, not administrations: nothing here shows a medication was given or taken. */
    public Bounded<MedicationOrder> history(Caller caller, long patientId, ResultLimit limit) {
        access.require(caller, Operation.MEDICATION_HISTORY, patientId);
        return orders.findByPatient(patientId, limit);
    }
}
