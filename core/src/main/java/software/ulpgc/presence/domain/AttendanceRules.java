package software.ulpgc.presence.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public final class AttendanceRules {
    public enum State { NOT_SCHEDULED, PENDING, PRESENT, EXIT_PENDING, ABSENT, INCIDENT, COMPLETE }

    public record Assessment(State state, long expectedMinutes, long workedMinutes,
                             long lateMinutes, long earlyMinutes, long deltaMinutes, List<String> incidents) {}

    public List<TimeRange> workedRanges(List<Punch> punches, Instant asOf) {
        List<TimeRange> ranges = new ArrayList<>();
        Instant entry = null;
        for (Punch punch : punches) {
            if (punch.at().isAfter(asOf)) break;
            if (punch.type() == Punch.Type.IN) {
                entry = punch.at();
            } else if (entry != null) {
                if (punch.at().isAfter(entry)) ranges.add(new TimeRange(entry, punch.at()));
                entry = null;
            }
        }
        if (entry != null && asOf.isAfter(entry)) ranges.add(new TimeRange(entry, asOf));
        return List.copyOf(ranges);
    }

    public Assessment assess(List<TimeRange> expected, List<Punch> punches, Instant asOf) {
        List<TimeRange> worked = workedRanges(punches, asOf);
        long expectedMinutes = duration(expected).toMinutes();
        long workedMinutes = duration(worked).toMinutes();
        if (expected.isEmpty()) {
            List<String> incidents = punches.isEmpty() ? List.of() : List.of("Fichajes sin tramo previsto");
            return new Assessment(State.NOT_SCHEDULED, 0, workedMinutes, 0, 0, workedMinutes, incidents);
        }

        long late = 0;
        long early = 0;
        int absent = 0;
        List<String> incidents = new ArrayList<>();
        for (TimeRange planned : expected) {
            List<TimeRange> actual = worked.stream().map(planned::intersection).filter(range -> range != null).toList();
            if (actual.isEmpty()) {
                if (!asOf.isBefore(planned.end())) {
                    absent++;
                    incidents.add("Tramo sin presencia");
                }
            } else {
                long delay = Duration.between(planned.start(), actual.getFirst().start()).toMinutes();
                long advance = asOf.isBefore(planned.end()) ? 0
                        : Duration.between(actual.getLast().end(), planned.end()).toMinutes();
                if (delay > 0) incidents.add("Retraso de " + delay + " min");
                if (advance > 0) incidents.add("Salida anticipada de " + advance + " min");
                late += delay;
                early += advance;
            }
        }

        boolean open = !punches.isEmpty() && punches.getLast().type() == Punch.Type.IN;
        boolean ended = !asOf.isBefore(expected.getLast().end());
        if (open && ended) incidents.add("Salida pendiente");
        return new Assessment(state(open, ended, punches.isEmpty(), absent, expected.size(), incidents),
                expectedMinutes, workedMinutes, late, early, workedMinutes - expectedMinutes, List.copyOf(incidents));
    }

    private State state(boolean open, boolean ended, boolean noPunches, int absent,
                        int expectedParts, List<String> incidents) {
        if (open) return ended ? State.EXIT_PENDING : State.PRESENT;
        if (absent == expectedParts && noPunches) return State.ABSENT;
        if (!incidents.isEmpty()) return State.INCIDENT;
        return ended ? State.COMPLETE : State.PENDING;
    }

    private Duration duration(List<TimeRange> ranges) {
        return ranges.stream().map(TimeRange::duration).reduce(Duration.ZERO, Duration::plus);
    }
}
