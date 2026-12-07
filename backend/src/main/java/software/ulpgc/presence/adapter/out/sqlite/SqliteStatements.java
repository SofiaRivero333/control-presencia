package software.ulpgc.presence.adapter.out.sqlite;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

final class SqliteStatements {
    private final Connection connection;

    SqliteStatements(Connection connection) {
        this.connection = connection;
    }

    long insertId(String sql, Object... values) {
        return query(sql, result -> result.getLong("id"), values).getFirst();
    }

    <T> List<T> query(String sql, Row<T> mapper, Object... values) {
        try (var prepared = prepare(sql, values); var rows = prepared.executeQuery()) {
            List<T> result = new ArrayList<>();
            while (rows.next()) result.add(mapper.map(rows));
            return List.copyOf(result);
        } catch (SQLException failure) {
            throw new IllegalStateException("No se pudo leer el registro de presencia.", failure);
        }
    }

    void update(String sql, Object... values) {
        try (var prepared = prepare(sql, values)) {
            prepared.executeUpdate();
        } catch (SQLException failure) {
            throw new IllegalStateException("No se pudo guardar el registro de presencia.", failure);
        }
    }

    private PreparedStatement prepare(String sql, Object[] values) throws SQLException {
        PreparedStatement statement = connection.prepareStatement(sql);
        try {
            for (int i = 0; i < values.length; i++) {
                Object value = values[i];
                statement.setObject(i + 1, value instanceof Instant || value instanceof LocalDate || value instanceof LocalTime
                        ? value.toString() : value);
            }
            return statement;
        } catch (SQLException failure) {
            statement.close();
            throw failure;
        }
    }

    @FunctionalInterface
    interface Row<T> {
        T map(ResultSet row) throws SQLException;
    }
}
