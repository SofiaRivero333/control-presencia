package software.ulpgc.presence.application.service;

import software.ulpgc.presence.application.Views;
import software.ulpgc.presence.application.port.in.PresenceUseCases;
import software.ulpgc.presence.application.port.out.PresenceStore;
import software.ulpgc.presence.domain.*;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

public final class PresenceService implements PresenceUseCases {
    private final PresenceStore store;
    private final PlanningService planning;
    private final PunchService punches;
    private final ReportingService reporting;

    public PresenceService(PresenceStore store, Clock clock) {
        this.store = store;
        this.planning = new PlanningService(store, clock);
        this.punches = new PunchService(store, clock);
        this.reporting = new ReportingService(store, clock);
    }

    @Override public List<Person> people() { return store.read(PresenceStore.Reader::people); }
    @Override public List<WorkSchedule> schedules() { return store.read(PresenceStore.Reader::schedules); }
    @Override public List<Assignment> assignments() { return store.read(PresenceStore.Reader::assignments); }
    @Override public List<CalendarException> exceptions() { return store.read(PresenceStore.Reader::exceptions); }
    @Override public List<Views.Audit> audit() { return store.read(PresenceStore.Reader::audit); }

    @Override
    public Person addPerson(String name) {
        return planning.addPerson(name);
    }

    @Override
    public WorkSchedule addSchedule(WorkSchedule schedule) {
        return planning.addSchedule(schedule);
    }

    @Override
    public Assignment assign(long personId, long scheduleId, LocalDate from, LocalDate until) {
        return planning.assign(personId, scheduleId, from, until);
    }

    @Override
    public CalendarException setException(CalendarException exception) {
        return planning.setException(exception);
    }

    @Override
    public Views.Current current(long personId) {
        return punches.current(personId);
    }

    @Override
    public Punch punch(long personId, Punch.Type type, String origin) {
        return punches.punch(personId, type, origin);
    }

    @Override
    public List<Views.Daily> report(Long personId, LocalDate from, LocalDate until) {
        return reporting.report(personId, from, until);
    }

    @Override
    public List<Views.Gap> coverage(LocalDate from, LocalDate until) {
        return reporting.coverage(from, until);
    }
}
