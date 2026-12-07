package software.ulpgc.presence.application.service;

import software.ulpgc.presence.application.Problem;
import software.ulpgc.presence.application.Views;
import software.ulpgc.presence.application.port.out.PresenceStore;
import software.ulpgc.presence.domain.*;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import static software.ulpgc.presence.application.Problem.Category.*;
import static software.ulpgc.presence.application.service.PresenceValidation.requirePerson;
import static software.ulpgc.presence.application.service.PresenceValidation.requireText;

final class PlanningService {
    private final PresenceStore store;
    private final Clock clock;

    PlanningService(PresenceStore store, Clock clock) {
        this.store = store;
        this.clock = clock;
    }

    Person addPerson(String name) {
        String cleanName = requireText(name, 100, "Indica el nombre de la persona.");
        return store.write(writer -> {
            Person person = writer.insert(new Person(0, cleanName));
            audit(writer, "PERSON_CREATED", "persona/" + person.id(), person.name());
            return person;
        });
    }

    WorkSchedule addSchedule(WorkSchedule schedule) {
        requireText(schedule.name(), 100, "Indica el nombre del horario.");
        if (schedule.kind() == WorkSchedule.Kind.GUARD) requireText(schedule.post(), 100, "Indica el puesto.");
        return store.write(writer -> {
            WorkSchedule saved = writer.insert(schedule);
            audit(writer, "SCHEDULE_CREATED", "horario/" + saved.id(), saved.name() + " · " + saved.kind());
            return saved;
        });
    }

    Assignment assign(long personId, long scheduleId, LocalDate from, LocalDate until) {
        if (until.isBefore(from)) throw new Problem(INVALID, "INVALID_PERIOD", "La fecha final precede a la inicial.");
        if (from.isBefore(LocalDate.now(clock))) throw new Problem(CONFLICT, "PAST_PERIOD", "La asignación debe comenzar hoy o después.");
        return store.write(writer -> {
            requirePerson(writer, personId);
            requireSchedule(writer, scheduleId);
            CalendarPlan calendar = new CalendarPlan(writer, clock.getZone());
            if (calendar.assignments(personId).stream().anyMatch(a -> a.overlaps(from, until))) {
                throw new Problem(CONFLICT, "ASSIGNMENT_OVERLAP", "La persona ya tiene un horario en ese periodo.");
            }
            Assignment saved = writer.insert(new Assignment(0, personId, scheduleId, from, until));
            verifyCalendarBoundary(writer, personId, from.minusDays(1), from);
            verifyCalendarBoundary(writer, personId, until, until.plusDays(1));
            audit(writer, "ASSIGNMENT_CREATED", "asignacion/" + saved.id(),
                    "Persona " + personId + " · Horario " + scheduleId + " · " + from + " a " + until);
            return saved;
        });
    }

    CalendarException setException(CalendarException exception) {
        if (!exception.date().isAfter(LocalDate.now(clock))) {
            throw new Problem(CONFLICT, "PAST_EXCEPTION", "Las excepciones se programan para fechas futuras.");
        }
        String reason = requireText(exception.reason(), 200, "Indica el motivo de la excepción.");
        return store.write(writer -> {
            requirePerson(writer, exception.personId());
            if (exception.scheduleId() != null) requireSchedule(writer, exception.scheduleId());
            CalendarException previous = writer.exceptions().stream()
                    .filter(item -> item.personId() == exception.personId() && item.date().equals(exception.date()))
                    .findFirst().orElse(null);
            CalendarException saved = writer.save(new CalendarException(exception.personId(), exception.date(),
                    exception.scheduleId(), reason));
            verifyCalendarBoundary(writer, saved.personId(), saved.date().minusDays(1), saved.date());
            verifyCalendarBoundary(writer, saved.personId(), saved.date(), saved.date().plusDays(1));
            audit(writer, "EXCEPTION_SAVED", "persona/" + saved.personId(),
                    saved.date() + " · " + description(previous) + " → " + description(saved));
            return saved;
        });
    }

    private void verifyCalendarBoundary(PresenceStore.Reader reader, long personId, LocalDate left, LocalDate right) {
        CalendarPlan calendar = new CalendarPlan(reader, clock.getZone());
        List<TimeRange> earlier = calendar.planned(personId, left).ranges();
        List<TimeRange> later = calendar.planned(personId, right).ranges();
        if (!earlier.isEmpty() && !later.isEmpty() && earlier.getLast().end().isAfter(later.getFirst().start())) {
            throw new Problem(CONFLICT, "SHIFT_OVERLAP", "El cambio solapa dos jornadas de la misma persona.");
        }
    }

    private WorkSchedule requireSchedule(PresenceStore.Reader reader, long id) {
        return reader.schedule(id).orElseThrow(() -> new Problem(NOT_FOUND, "SCHEDULE_NOT_FOUND", "El horario no existe."));
    }

    private String description(CalendarException exception) {
        if (exception == null) return "Sin excepción";
        return (exception.scheduleId() == null ? "Día libre" : "Horario " + exception.scheduleId()) + " · " + exception.reason();
    }

    private void audit(PresenceStore.Writer writer, String action, String subject, String detail) {
        writer.audit(new Views.Audit(0, clock.instant(), action, subject, detail));
    }
}