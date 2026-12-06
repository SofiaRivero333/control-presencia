package software.ulpgc.presence.domain;

import java.time.LocalDate;

public record Assignment(long id, long personId, long scheduleId, LocalDate from, LocalDate until) {
    public boolean includes(LocalDate date) {
        return !date.isBefore(from) && !date.isAfter(until);
    }

    public boolean overlaps(LocalDate first, LocalDate last) {
        return !until.isBefore(first) && !from.isAfter(last);
    }
}
