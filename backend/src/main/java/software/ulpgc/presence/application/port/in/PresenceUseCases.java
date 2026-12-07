package software.ulpgc.presence.application.port.in;

import software.ulpgc.presence.application.Views;
import software.ulpgc.presence.domain.*;

import java.time.LocalDate;
import java.util.List;

public interface PresenceUseCases {
    List<Person> people();
    Person addPerson(String name);
    List<WorkSchedule> schedules();
    WorkSchedule addSchedule(WorkSchedule schedule);
    List<Assignment> assignments();
    Assignment assign(long personId, long scheduleId, LocalDate from, LocalDate until);
    List<CalendarException> exceptions();
    CalendarException setException(CalendarException exception);
    Views.Current current(long personId);
    Punch punch(long personId, Punch.Type type, String origin);
    List<Views.Daily> report(Long personId, LocalDate from, LocalDate until);
    List<Views.Gap> coverage(LocalDate from, LocalDate until);
    List<Views.Audit> audit();
}
