package software.ulpgc.presence.adapter.out.sqlite;

import software.ulpgc.presence.application.Views;
import software.ulpgc.presence.domain.Punch;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

final class SqliteActivity {
    private final SqliteStatements sql;

    SqliteActivity(SqliteStatements sql) {
        this.sql = sql;
    }

    Optional<Punch> lastPunch(long personId) {
        return sql.query("SELECT * FROM punch WHERE person_id = ? ORDER BY id DESC LIMIT 1", this::punch, personId)
                .stream().findFirst();
    }

    List<Punch> punches(Long personId, LocalDate from, LocalDate until) {
        if (personId == null) {
            return sql.query("SELECT * FROM punch WHERE work_date BETWEEN ? AND ? ORDER BY id", this::punch, from, until);
        }
        return sql.query("SELECT * FROM punch WHERE person_id = ? AND work_date BETWEEN ? AND ? ORDER BY id",
                this::punch, personId, from, until);
    }

    Punch insert(Punch punch) {
        long id = sql.insertId("INSERT INTO punch(person_id, type, happened_at, work_date, origin) VALUES (?, ?, ?, ?, ?) RETURNING id",
                punch.personId(), punch.type().name(), punch.at(), punch.workDate(), punch.origin());
        return new Punch(id, punch.personId(), punch.type(), punch.at(), punch.workDate(), punch.origin());
    }

    private Punch punch(ResultSet row) throws SQLException {
        return new Punch(row.getLong("id"), row.getLong("person_id"), Punch.Type.valueOf(row.getString("type")),
                Instant.parse(row.getString("happened_at")), LocalDate.parse(row.getString("work_date")), row.getString("origin"));
    }

    List<Views.Audit> audit() {
        return sql.query("SELECT * FROM audit_event ORDER BY id DESC LIMIT 200", row -> new Views.Audit(row.getLong("id"),
                Instant.parse(row.getString("happened_at")), row.getString("action"), row.getString("subject"), row.getString("detail")));
    }

    void audit(Views.Audit event) {
        sql.update("INSERT INTO audit_event(happened_at, action, subject, detail) VALUES (?, ?, ?, ?)",
                event.at(), event.action(), event.subject(), event.detail());
    }
}