package software.ulpgc.presence.adapter.out.sqlite;

import software.ulpgc.presence.application.Views;
import software.ulpgc.presence.application.port.out.PresenceStore;
import software.ulpgc.presence.domain.*;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

final class SqliteSession implements PresenceStore.Writer {
    private final SqliteStatements sql;
    private final SqliteSchedules schedules;
    private final SqliteActivity activity;

    SqliteSession(Connection connection) {
        sql = new SqliteStatements(connection);
        schedules = new SqliteSchedules(sql);
        activity = new SqliteActivity(sql);
    }

    @Override public List<Person> people() {
        return sql.query("SELECT id, name FROM person ORDER BY id", this::person);
    }

    @Override public Optional<Person> person(long id) {
        return sql.query("SELECT id, name FROM person WHERE id = ?", this::person, id).stream().findFirst();
    }

    @Override public Person insert(Person person) {
        long id = sql.insertId("INSERT INTO person(name) VALUES (?) RETURNING id", person.name());
        return new Person(id, person.name());
    }

    private Person person(ResultSet row) throws SQLException {
        return new Person(row.getLong("id"), row.getString("name"));
    }

    @Override public List<WorkSchedule> schedules() {
        return schedules.list();
    }

    @Override public Optional<WorkSchedule> schedule(long id) {
        return schedules.find(id);
    }

    @Override public WorkSchedule insert(WorkSchedule schedule) {
        return schedules.insert(schedule);
    }

    @Override public List<Assignment> assignments() {
        return schedules.assignments();
    }

    @Override public Assignment insert(Assignment assignment) {
        return schedules.insert(assignment);
    }

    @Override public List<CalendarException> exceptions() {
        return schedules.exceptions();
    }

    @Override public CalendarException save(CalendarException exception) {
        return schedules.save(exception);
    }

    @Override public Optional<Punch> lastPunch(long personId) {
        return activity.lastPunch(personId);
    }

    @Override public List<Punch> punches(Long personId, LocalDate from, LocalDate until) {
        return activity.punches(personId, from, until);
    }

    @Override public Punch insert(Punch punch) {
        return activity.insert(punch);
    }

    @Override public List<Views.Audit> audit() {
        return activity.audit();
    }

    @Override public void audit(Views.Audit event) {
        activity.audit(event);
    }
}

