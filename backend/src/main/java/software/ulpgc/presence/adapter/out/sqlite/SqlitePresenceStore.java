package software.ulpgc.presence.adapter.out.sqlite;

import org.sqlite.SQLiteConfig;
import software.ulpgc.presence.application.port.out.PresenceStore;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Objects;
import java.util.function.Function;

public final class SqlitePresenceStore implements PresenceStore {
    private final String url;

    public SqlitePresenceStore(Path database) {
        try {
            Path location = database.toAbsolutePath().normalize();
            Files.createDirectories(location.getParent());
            url = "jdbc:sqlite:" + location;
            initialize();
        } catch (IOException | SQLException failure) {
            throw new IllegalStateException("No se pudo inicializar SQLite.", failure);
        }
    }

    private void initialize() throws SQLException, IOException {
        try (var connection = open(false);
             var statement = connection.createStatement();
             var schema = Objects.requireNonNull(getClass().getResourceAsStream("/schema.sql"))) {
            statement.execute("PRAGMA journal_mode=WAL");
            for (String command : new String(schema.readAllBytes(), StandardCharsets.UTF_8).split(";")) {
                if (!command.isBlank()) statement.execute(command);
            }
        }
    }

    @Override public <T> T read(Function<Reader, T> action) {
        return transaction(false, action::apply);
    }

    @Override public <T> T write(Function<Writer, T> action) {
        return transaction(true, action::apply);
    }

    private Connection open(boolean write) throws SQLException {
        SQLiteConfig config = new SQLiteConfig();
        config.enforceForeignKeys(true);
        config.setBusyTimeout(5000);
        config.setTransactionMode(write ? SQLiteConfig.TransactionMode.IMMEDIATE : SQLiteConfig.TransactionMode.DEFERRED);
        return DriverManager.getConnection(url, config.toProperties());
    }

    private <T> T transaction(boolean write, Function<SqliteSession, T> action) {
        try (var connection = open(write)) {
            connection.setAutoCommit(false);
            try {
                T result = action.apply(new SqliteSession(connection));
                connection.commit();
                return result;
            } catch (RuntimeException | SQLException failure) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackFailure) {
                    failure.addSuppressed(rollbackFailure);
                }
                throw failure;
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("No se pudo completar la transacción de presencia.", failure);
        }
    }
}