package software.ulpgc.presence.application;

import software.ulpgc.presence.domain.*;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class Views {
    private Views() {}

    public record Current(Person person, LocalDate workDate, Instant now, boolean present,
                          String schedule, List<TimeRange> expected, List<Punch> punches) {}

    public record Daily(Person person, LocalDate date, String schedule, List<TimeRange> expected,
                        List<Punch> punches, AttendanceRules.Assessment assessment) {}

    public record Gap(String post, TimeRange range) {}

    public record Audit(long id, Instant at, String action, String subject, String detail) {}
}

