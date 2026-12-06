package software.ulpgc.presence.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Optional;

public record ShiftPart(LocalTime start, LocalTime end) {
    public ShiftPart {
        if (start.equals(end)) throw new IllegalArgumentException("La hora inicial y la final deben ser distintas.");
    }

    public boolean overnight() {
        return end.isBefore(start);
    }

    public Optional<TimeRange> on(LocalDate date, ZoneId zone) {
        LocalDate endingDate = overnight() ? date.plusDays(1) : date;
        Instant from = instant(date.atTime(start), zone);
        Instant until = instant(endingDate.atTime(end), zone);
        return from.isBefore(until) ? Optional.of(new TimeRange(from, until)) : Optional.empty();
    }

    private Instant instant(LocalDateTime local, ZoneId zone) {
        var transition = zone.getRules().getTransition(local);
        if (transition != null && transition.isGap()) return transition.getInstant();
        return local.atZone(zone).toInstant();
    }
}
