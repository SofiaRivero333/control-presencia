package software.ulpgc.presence.contract;

import java.util.List;

public final class Api {
    private Api() {}

    public record Error(String code, String message) {}
    public record Config(String zone, String date) {}
    public record PersonInput(String name) {}
    public record Person(long id, String name) {}
    public record Part(String start, String end) {}
    public record ScheduleInput(String name, String kind, List<String> days, List<Part> parts, String post) {}
    public record Schedule(long id, String name, String kind, List<String> days, List<Part> parts, String post) {}
    public record AssignmentInput(Long personId, Long scheduleId, String from, String until) {}
    public record Assignment(long id, long personId, long scheduleId, String from, String until) {}
    public record ExceptionInput(Long personId, String date, Long scheduleId, String reason) {}
    public record Exception(long personId, String date, Long scheduleId, String reason) {}
    public record PunchInput(Long personId, String type, String origin) {}
    public record Punch(long id, long personId, String type, String at, String workDate, String origin) {}
    public record Range(String start, String end) {}

    public record Current(Person person, String workDate, String now, boolean present,
                          String schedule, List<Range> expected, List<Punch> punches) {}

    public record Daily(Person person, String date, String schedule, List<Range> expected, List<Punch> punches,
                        String state, long expectedMinutes, long workedMinutes, long lateMinutes,
                        long earlyMinutes, long deltaMinutes, List<String> incidents) {}

    public record Gap(String post, String start, String end, long minutes) {}
    public record Audit(long id, String at, String action, String subject, String detail) {}
}
