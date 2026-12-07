package software.ulpgc.presence.adapter.out.sqlite;

import software.ulpgc.presence.domain.Assignment;
import software.ulpgc.presence.domain.CalendarException;
import software.ulpgc.presence.domain.ShiftPart;
import software.ulpgc.presence.domain.WorkSchedule;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

final class SqliteSchedules {
    private record PartRow(long scheduleId, ShiftPart part) {}

    private final SqliteStatements sql;

    SqliteSchedules(SqliteStatements sql) {
        this.sql = sql;
    }

    List<WorkSchedule> list() {
        Map<Long, List<ShiftPart>> parts = sql.query("SELECT * FROM schedule_part ORDER BY schedule_id, position",
                        row -> new PartRow(row.getLong("schedule_id"), part(row))).stream()
                .collect(Collectors.groupingBy(PartRow::scheduleId, Collectors.mapping(PartRow::part, Collectors.toList())));
        return sql.query("SELECT * FROM schedule ORDER BY id", row -> schedule(row, parts.get(row.getLong("id"))));
    }

    Optional<WorkSchedule> find(long id) {
        List<ShiftPart> parts = sql.query("SELECT * FROM schedule_part WHERE schedule_id = ? ORDER BY position", this::part, id);
        return sql.query("SELECT * FROM schedule WHERE id = ?", row -> schedule(row, parts), id).stream().findFirst();
    }

    WorkSchedule insert(WorkSchedule schedule) {
        String days = schedule.days().stream().sorted().map(Enum::name).collect(Collectors.joining(","));
        long id = sql.insertId("INSERT INTO schedule(name, kind, days, post) VALUES (?, ?, ?, ?) RETURNING id",
                schedule.name(), schedule.kind().name(), days, schedule.post());
        int position = 0;
        for (ShiftPart part : schedule.parts()) {
            sql.update("INSERT INTO schedule_part(schedule_id, position, starts_at, ends_at) VALUES (?, ?, ?, ?)",
                    id, position++, part.start(), part.end());
        }
        return new WorkSchedule(id, schedule.name(), schedule.kind(), schedule.days(), schedule.parts(), schedule.post());
    }

    private ShiftPart part(ResultSet row) throws SQLException {
        return new ShiftPart(LocalTime.parse(row.getString("starts_at")), LocalTime.parse(row.getString("ends_at")));
    }

    private WorkSchedule schedule(ResultSet row, List<ShiftPart> parts) throws SQLException {
        Set<DayOfWeek> days = Arrays.stream(row.getString("days").split(","))
                .map(DayOfWeek::valueOf).collect(Collectors.toSet());
        return new WorkSchedule(row.getLong("id"), row.getString("name"),
                WorkSchedule.Kind.valueOf(row.getString("kind")), days, parts, row.getString("post"));
    }

    List<Assignment> assignments() {
        return sql.query("SELECT * FROM assignment ORDER BY starts_on, id", row -> new Assignment(row.getLong("id"),
                row.getLong("person_id"), row.getLong("schedule_id"), LocalDate.parse(row.getString("starts_on")),
                LocalDate.parse(row.getString("ends_on"))));
    }

    Assignment insert(Assignment assignment) {
        long id = sql.insertId("INSERT INTO assignment(person_id, schedule_id, starts_on, ends_on) VALUES (?, ?, ?, ?) RETURNING id",
                assignment.personId(), assignment.scheduleId(), assignment.from(), assignment.until());
        return new Assignment(id, assignment.personId(), assignment.scheduleId(), assignment.from(), assignment.until());
    }

    List<CalendarException> exceptions() {
        return sql.query("SELECT * FROM calendar_exception ORDER BY work_date, person_id", row ->
                new CalendarException(row.getLong("person_id"), LocalDate.parse(row.getString("work_date")),
                        row.getObject("schedule_id") == null ? null : row.getLong("schedule_id"), row.getString("reason")));
    }

    CalendarException save(CalendarException exception) {
        sql.update("""
                INSERT INTO calendar_exception(person_id, work_date, schedule_id, reason) VALUES (?, ?, ?, ?)
                ON CONFLICT(person_id, work_date) DO UPDATE SET schedule_id = excluded.schedule_id, reason = excluded.reason
                """, exception.personId(), exception.date(), exception.scheduleId(), exception.reason());
        return exception;
    }
}
