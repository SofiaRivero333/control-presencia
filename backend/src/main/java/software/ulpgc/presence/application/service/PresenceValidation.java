package software.ulpgc.presence.application.service;

import software.ulpgc.presence.application.Problem;
import software.ulpgc.presence.application.port.out.PresenceStore;
import software.ulpgc.presence.domain.Person;

import static software.ulpgc.presence.application.Problem.Category.INVALID;
import static software.ulpgc.presence.application.Problem.Category.NOT_FOUND;

final class PresenceValidation {
    private PresenceValidation() {}

    static Person requirePerson(PresenceStore.Reader reader, long id) {
        return reader.person(id).orElseThrow(() -> new Problem(NOT_FOUND, "PERSON_NOT_FOUND", "La persona no existe."));
    }

    static String requireText(String value, int maxLength, String error) {
        if (value == null || value.isBlank() || value.strip().length() > maxLength)
            throw new Problem(INVALID, "INVALID_FIELD", error + " Máximo " + maxLength + " caracteres.");
        return value.strip();
    }
}
