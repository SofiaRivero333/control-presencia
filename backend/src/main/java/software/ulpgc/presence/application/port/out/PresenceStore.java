package software.ulpgc.presence.application.port.out;

import software.ulpgc.presence.application.Views;
import software.ulpgc.presence.domain.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

public interface PresenceStore {
    <T> T read(Function<Reader, T> action);
    <T> T write(Function<Writer, T> action);

    interface Reader {
        List<Person> people();
        Optional<Person> person(long id);
        List<WorkSchedule> schedules();
        Optional<WorkSchedule> schedule(long id);
        List<Assignment> assignments();
        List<CalendarException> exceptions();
        Optional<Punch> lastPunch(long personId);
        List<Punch> punches(Long personId, LocalDate from, LocalDate until);
        List<Views.Audit> audit();
    }

    interface Writer extends Reader {
        Person insert(Person person);
        WorkSchedule insert(WorkSchedule schedule);
        Assignment insert(Assignment assignment);
        CalendarException save(CalendarException exception);
        Punch insert(Punch punch);
        void audit(Views.Audit event);
    }
}
