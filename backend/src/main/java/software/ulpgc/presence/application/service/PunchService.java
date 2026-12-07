package software.ulpgc.presence.application.service;

import software.ulpgc.presence.application.Problem;
import software.ulpgc.presence.application.Views;
import software.ulpgc.presence.application.port.out.PresenceStore;
import software.ulpgc.presence.domain.*;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static software.ulpgc.presence.application.Problem.Category.CONFLICT;
import static software.ulpgc.presence.application.service.PresenceValidation.requirePerson;
import static software.ulpgc.presence.application.service.PresenceValidation.requireText;

final class PunchService {
    private final PresenceStore store;
    private final Clock clock;

    PunchService(PresenceStore store, Clock clock) {
        this.store = store;
        this.clock = clock;
    }

    Views.Current current(long personId) {
        Instant now = clock.instant();
        return store.read(reader -> {
            Person person = requirePerson(reader, personId);
            CalendarPlan calendar = new CalendarPlan(reader, clock.getZone());
            Punch last = reader.lastPunch(personId).orElse(null);
            boolean present = last != null && last.type() == Punch.Type.IN;
            LocalDate date = present ? last.workDate() : dayForEntry(calendar, personId, now);
            CalendarPlan.Planned plan = calendar.planned(personId, date);
            return new Views.Current(person, date, now, present, plan.name(), plan.ranges(),
                    reader.punches(personId, date, date));
        });
    }

    Punch punch(long personId, Punch.Type type, String origin) {
        String source = requireText(origin, 60, "Indica el origen del fichaje.");
        return store.write(writer -> {
            requirePerson(writer, personId);
            Instant now = clock.instant();
            Punch last = writer.lastPunch(personId).orElse(null);
            if (last != null && last.type() == type) {
                throw new Problem(CONFLICT, "DUPLICATE_PUNCH", "Ya existe un fichaje de ese tipo pendiente del contrario.");
            }
            if (type == Punch.Type.OUT && last == null)
                throw new Problem(CONFLICT, "NO_ENTRY", "Registra una entrada antes de fichar la salida.");
            if (last != null && !now.isAfter(last.at()))
                throw new Problem(CONFLICT, "INVALID_PUNCH_TIME", "El fichaje debe ser posterior al anterior.");

            CalendarPlan calendar = new CalendarPlan(writer, clock.getZone());
            LocalDate date = type == Punch.Type.OUT ? last.workDate() : dayForEntry(calendar, personId, now);
            if (type == Punch.Type.IN) checkWorkDay(calendar, personId, date);
            Punch saved = writer.insert(new Punch(0, personId, type, now, date, source));
            writer.audit(new Views.Audit(0, clock.instant(), "PUNCH_" + type, "fichaje/" + saved.id(),
                    "Persona " + personId + " · " + date + " · " + source));
            return saved;
        });
    }

    private LocalDate dayForEntry(CalendarPlan calendar, long personId, Instant now) {
        LocalDate date = now.atZone(clock.getZone()).toLocalDate();
        List<TimeRange> previous = calendar.planned(personId, date.minusDays(1)).ranges();
        if (!previous.isEmpty() && previous.getLast().end().isAfter(now)) return date.minusDays(1);
        return date;
    }

    private void checkWorkDay(CalendarPlan calendar, long personId, LocalDate date) {
        if (!calendar.planned(personId, date).ranges().isEmpty()) return;
        List<Assignment> assignments = calendar.assignments(personId);
        if (!assignments.isEmpty() && assignments.stream().noneMatch(a -> a.includes(date))) {
            throw new Problem(CONFLICT, "OUTSIDE_PERIOD", "La jornada queda fuera del periodo asignado.");
        }
        throw new Problem(CONFLICT, "NO_SCHEDULE", "La persona no tiene un tramo previsto para esta jornada.");
    }
}
