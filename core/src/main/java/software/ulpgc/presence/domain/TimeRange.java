package software.ulpgc.presence.domain;

import java.time.Duration;
import java.time.Instant;

public record TimeRange(Instant start, Instant end) {

    public TimeRange {
        if (!start.isBefore(end)) {
            throw new IllegalArgumentException("El tramo debe tener una duración positiva.");
        }
    }

    public TimeRange intersection(TimeRange other) {
        Instant first = start.isAfter(other.start) ? start : other.start;
        Instant last = end.isBefore(other.end) ? end : other.end;
        return first.isBefore(last) ? new TimeRange(first, last) : null;
    }

    public Duration duration() {
        return Duration.between(start, end);
    }
}