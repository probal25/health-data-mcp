package ws.probal.healthdata.application.service;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;

import ws.probal.healthdata.application.access.Caller;
import ws.probal.healthdata.application.access.PatientAccess;
import ws.probal.healthdata.application.repository.PatientRepository;
import ws.probal.healthdata.domain.patient.Patient;
import ws.probal.healthdata.domain.query.Bounded;
import ws.probal.healthdata.domain.query.InvalidRequestException;
import ws.probal.healthdata.domain.query.ResultLimit;

/**
 * Use case: find a patient by what a user knows. Deliberately narrow, with exact matches
 * only, so that it cannot be used to browse patients.
 */
@Service
public class PatientSearchService {

    static final ResultLimit SEARCH_LIMIT = new ResultLimit(10);

    private static final int MAX_NAME_LENGTH = 100;
    private static final Pattern MRN = Pattern.compile("SYN-[0-9]{6}");

    private final PatientAccess access;
    private final PatientRepository patients;

    PatientSearchService(PatientAccess access, PatientRepository patients) {
        this.access = access;
        this.patients = patients;
    }

    /**
     * Either {@code mrn} alone, or {@code familyName} with {@code dateOfBirth}. Patients
     * the caller may not read are left out, as if they did not match.
     */
    public Bounded<Patient> search(Caller caller, Optional<String> mrn,
            Optional<String> familyName, Optional<LocalDate> dateOfBirth) {
        Objects.requireNonNull(caller, "caller");
        boolean byMrn = mrn.isPresent() && familyName.isEmpty() && dateOfBirth.isEmpty();
        boolean byName = mrn.isEmpty() && familyName.isPresent() && dateOfBirth.isPresent();
        if (!byMrn && !byName) {
            throw new InvalidRequestException(
                    "Give either mrn alone, or familyName together with dateOfBirth");
        }
        if (byMrn) {
            return readable(caller, Bounded.of(
                    patients.findByMrn(requireMrn(mrn.get())).stream().toList(), SEARCH_LIMIT));
        }
        return readable(caller, patients.findByFamilyNameAndBirthDate(
                requireName(familyName.get()), dateOfBirth.get(), SEARCH_LIMIT));
    }

    private Bounded<Patient> readable(Caller caller, Bounded<Patient> matches) {
        var visible = access.readable(caller, matches.items());
        // With nothing to show, "more exist" would reveal patients the caller may not read.
        return new Bounded<>(visible, matches.truncated() && !visible.isEmpty());
    }

    // The rejected text is not repeated in these messages.

    private static String requireMrn(String mrn) {
        if (!MRN.matcher(mrn).matches()) {
            throw new InvalidRequestException("mrn must look like SYN-000001");
        }
        return mrn;
    }

    private static String requireName(String name) {
        if (name.isBlank() || name.length() > MAX_NAME_LENGTH
                || name.chars().anyMatch(Character::isISOControl)) {
            throw new InvalidRequestException("familyName must be 1 to " + MAX_NAME_LENGTH
                    + " characters of text");
        }
        return name;
    }
}
