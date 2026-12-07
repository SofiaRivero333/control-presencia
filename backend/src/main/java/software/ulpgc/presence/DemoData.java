package software.ulpgc.presence;

import software.ulpgc.presence.application.Views;
import software.ulpgc.presence.application.port.out.PresenceStore;
import software.ulpgc.presence.domain.*;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

final class DemoData {
    private DemoData() {}

    static void seed(PresenceStore store, Clock clock) {
        LocalDate today = LocalDate.now(clock);
        LocalDate yesterday = today.minusDays(1);
        store.write(db -> {
            if (!db.people().isEmpty()) return false;
            Person office = db.insert(new Person(0, "Lucía Martín"));
            Person restaurant = db.insert(new Person(0, "Mario Vega"));
            Person night = db.insert(new Person(0, "Clara León"));
            Person handover = db.insert(new Person(0, "Daniel Reyes"));

            Set<DayOfWeek> weekdays = EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY);
            Set<DayOfWeek> everyDay = EnumSet.allOf(DayOfWeek.class);
            WorkSchedule continuous = db.insert(new WorkSchedule(0, "Oficina", WorkSchedule.Kind.CONTINUOUS,
                    weekdays, List.of(part("08:00", "16:00")), null));
            WorkSchedule split = db.insert(new WorkSchedule(0, "Restaurante", WorkSchedule.Kind.SPLIT,
                    everyDay, List.of(part("10:00", "14:00"), part("17:00", "21:00")), null));
            WorkSchedule overnight = db.insert(new WorkSchedule(0, "Guardia de noche", WorkSchedule.Kind.GUARD,
                    everyDay, List.of(part("22:00", "06:00")), "Urgencias"));
            WorkSchedule morning = db.insert(new WorkSchedule(0, "Relevo de mañana", WorkSchedule.Kind.GUARD,
                    everyDay, List.of(part("06:00", "14:00")), "Urgencias"));

            assign(db, office, continuous, today.minusWeeks(4), today.plusMonths(2));
            assign(db, restaurant, split, today.minusWeeks(4), today.plusMonths(2));
            assign(db, night, overnight, yesterday.minusDays(1), yesterday.minusDays(1));
            assign(db, handover, morning, yesterday, yesterday);

            LocalDate officeDay = yesterday;
            while (!weekdays.contains(officeDay.getDayOfWeek())) officeDay = officeDay.minusDays(1);
            ZoneId zone = clock.getZone();
            session(db, office, officeDay, "08:00", officeDay, "16:00", zone);
            session(db, restaurant, yesterday, "10:12", yesterday, "14:00", zone);
            session(db, restaurant, yesterday, "17:00", yesterday, "21:00", zone);
            session(db, night, yesterday.minusDays(1), "22:00", yesterday, "06:00", zone);
            session(db, handover, yesterday, "06:18", yesterday, "14:00", zone);
            db.audit(new Views.Audit(0, clock.instant(), "DEMO_LOADED", "sistema",
                    "Personas ficticias, horarios y fichajes de ejemplo."));
            return true;
        });
    }

    private static ShiftPart part(String from, String until) {
        return new ShiftPart(LocalTime.parse(from), LocalTime.parse(until));
    }

    private static void assign(PresenceStore.Writer db, Person person, WorkSchedule schedule, LocalDate from, LocalDate until) {
        db.insert(new Assignment(0, person.id(), schedule.id(), from, until));
    }

    private static void session(PresenceStore.Writer db, Person person, LocalDate entry, String entryTime,
                                LocalDate exit, String exitTime, ZoneId zone) {
        db.insert(new Punch(0, person.id(), Punch.Type.IN, entry.atTime(LocalTime.parse(entryTime)).atZone(zone).toInstant(),
                entry, "DEMO"));
        db.insert(new Punch(0, person.id(), Punch.Type.OUT, exit.atTime(LocalTime.parse(exitTime)).atZone(zone).toInstant(),
                entry, "DEMO"));
    }
}
