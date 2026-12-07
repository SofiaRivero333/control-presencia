package software.ulpgc.presence.application.service;

import software.ulpgc.presence.application.port.out.PresenceStore;
import software.ulpgc.presence.domain.*;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

final class CalendarPlan {
    record Day(long personId, LocalDate date) {}
    record Planned(WorkSchedule schedule, List<TimeRange> ranges) {
        String name() {
            return schedule == null ? null : schedule.name();
        }
    }

    private final Map<Long, WorkSchedule> schedules;
    private final Map<Long, List<Assignment>> assignments;
    private final Map<Day, CalendarException> exceptions;
    private final ZoneId zone;

    CalendarPlan(PresenceStore.Reader store, ZoneId zone) {
        this.zone = zone;
        schedules = store.schedules().stream().collect(Collectors.toMap(WorkSchedule::id, schedule -> schedule));
        assignments = store.assignments().stream().collect(Collectors.groupingBy(Assignment::personId));
        exceptions = store.exceptions().stream().collect(Collectors.toMap(
                item -> new Day(item.personId(), item.date()), item -> item));
    }

    Planned planned(long personId, LocalDate date) {
        CalendarException exception = exceptions.get(new Day(personId, date));
        if (exception != null) {
            if (exception.scheduleId() == null) return new Planned(null, List.of());
            WorkSchedule schedule = schedules.get(exception.scheduleId());
            return new Planned(schedule, schedule.partsOn(date, zone));
        }
        return assignments(personId).stream().filter(assignment -> assignment.includes(date))
                .map(assignment -> schedules.get(assignment.scheduleId()))
                .findFirst().map(schedule -> new Planned(schedule, schedule.on(date, zone)))
                .orElseGet(() -> new Planned(null, List.of()));
    }

    List<Assignment> assignments(long personId) {
        return assignments.getOrDefault(personId, List.of());
    }
}
