package software.ulpgc.presence.domain;

import java.time.LocalDate;

public record CalendarException(long personId, LocalDate date, Long scheduleId, String reason) {}
