package software.ulpgc.presence.domain;

import java.time.Instant;
import java.time.LocalDate;

public record Punch(long id, long personId, Type type, Instant at, LocalDate workDate, String origin) {
    public enum Type { IN, OUT }
}
