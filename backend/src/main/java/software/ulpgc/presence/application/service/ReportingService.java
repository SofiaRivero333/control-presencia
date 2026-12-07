package software.ulpgc.presence.application.service;

import software.ulpgc.presence.application.Problem;
import software.ulpgc.presence.application.Views;
import software.ulpgc.presence.application.port.out.PresenceStore;
import software.ulpgc.presence.domain.*;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

import static software.ulpgc.presence.application.Problem.Category.INVALID;
import static software.ulpgc.presence.application.service.PresenceValidation.requirePerson;

final class ReportingService {
    private final PresenceStore store;
    private final Clock clock;
    private final AttendanceRules attendance = new AttendanceRules();
    private final CoverageRules coverage = new CoverageRules();

    ReportingService(PresenceStore store, Clock clock) {
        this.store = store;
        this.clock = clock;
    }

    List<Views.Daily> report(Long personId, LocalDate from, LocalDate until) {
        verifyReportPeriod(from, until);
        Instant now = clock.instant();
        return store.read(reader -> {
            List<Person> people = personId == null ? reader.people() : List.of(requirePerson(reader, personId));
            CalendarPlan calendar = new CalendarPlan(reader, clock.getZone());
            Map<CalendarPlan.Day, List<Punch>> punches = byWorkDay(reader.punches(personId, from, until));
            var rows = new ArrayList<Views.Daily>();
            for (LocalDate date : from.datesUntil(until.plusDays(1)).toList()) {
                for (Person person : people) {
                    CalendarPlan.Planned plan = calendar.planned(person.id(), date);
                    List<Punch> events = punches.getOrDefault(new CalendarPlan.Day(person.id(), date), List.of());
                    rows.add(new Views.Daily(person, date, plan.name(), plan.ranges(), events,
                            attendance.assess(plan.ranges(), events, now)));
                }
            }
            return List.copyOf(rows);
        });
    }

    List<Views.Gap> coverage(LocalDate from, LocalDate until) {
        verifyReportPeriod(from, until);
        Instant start = from.atStartOfDay(clock.getZone()).toInstant();
        Instant end = until.plusDays(1).atStartOfDay(clock.getZone()).toInstant();
        Instant now = clock.instant();
        if (now.isBefore(end)) end = now;
        if (!start.isBefore(end)) return List.of();
        TimeRange window = new TimeRange(start, end);

        return store.read(reader -> {
            LocalDate first = from.minusDays(1);
            CalendarPlan calendar = new CalendarPlan(reader, clock.getZone());
            Map<CalendarPlan.Day, List<Punch>> punches = byWorkDay(reader.punches(null, first, until));
            Map<String, List<TimeRange>> required = new TreeMap<>();
            Map<String, List<TimeRange>> observed = new TreeMap<>();
            List<Person> people = reader.people();
            for (LocalDate date : first.datesUntil(until.plusDays(1)).toList()) {
                for (Person person : people) {
                    CalendarPlan.Planned plan = calendar.planned(person.id(), date);
                    if (plan.ranges().isEmpty() || plan.schedule().kind() != WorkSchedule.Kind.GUARD) continue;
                    String post = plan.schedule().post();
                    addWithin(required, post, plan.ranges(), window);
                    List<Punch> events = punches.getOrDefault(new CalendarPlan.Day(person.id(), date), List.of());
                    addWithin(observed, post, attendance.workedRanges(events, now), window);
                }
            }
            return required.entrySet().stream().flatMap(post -> coverage.gaps(post.getValue(),
                                    observed.getOrDefault(post.getKey(), List.of())).stream()
                            .map(gap -> new Views.Gap(post.getKey(), gap)))
                    .sorted(Comparator.comparing(gap -> gap.range().start())).toList();
        });
    }

    private void addWithin(Map<String, List<TimeRange>> ranges, String post,
                           List<TimeRange> candidates, TimeRange window) {
        for (TimeRange candidate : candidates) {
            TimeRange clipped = candidate.intersection(window);
            if (clipped != null) ranges.computeIfAbsent(post, key -> new ArrayList<>()).add(clipped);
        }
    }

    private Map<CalendarPlan.Day, List<Punch>> byWorkDay(List<Punch> punches) {
        return punches.stream().collect(Collectors.groupingBy(punch -> new CalendarPlan.Day(punch.personId(), punch.workDate())));
    }

    private void verifyReportPeriod(LocalDate from, LocalDate until) {
        if (until.isBefore(from) || until.isAfter(from.plusDays(30)))
            throw new Problem(INVALID, "INVALID_PERIOD", "Selecciona un periodo de entre 1 y 31 días.");
    }
}
