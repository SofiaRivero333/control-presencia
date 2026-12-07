package software.ulpgc.presence;

import io.javalin.Javalin;
import software.ulpgc.presence.adapter.in.http.PresenceHttp;
import software.ulpgc.presence.adapter.out.sqlite.SqlitePresenceStore;
import software.ulpgc.presence.application.port.in.PresenceUseCases;
import software.ulpgc.presence.application.service.PresenceService;

import java.nio.file.Path;
import java.time.Clock;
import java.time.ZoneId;
import java.util.List;

public final class BackendMain {
    private BackendMain() {}

    public static void main(String[] args) {
        List<String> flags = List.of(args);
        int port = Integer.parseInt(setting("PRESENCE_PORT", "7070"));
        Clock clock = Clock.system(ZoneId.of(setting("PRESENCE_ZONE", "Atlantic/Canary")));
        Path database = Path.of(setting("PRESENCE_DB", "data/presencia.db"));
        var store = new SqlitePresenceStore(database);
        if (!flags.contains("--no-demo")) DemoData.seed(store, clock);
        var app = createApp(new PresenceService(store, clock), clock);
        app.start("127.0.0.1", port);
    }

    static Javalin createApp(PresenceUseCases service, Clock clock) {
        Javalin app = Javalin.create(config -> {
            config.showJavalinBanner = false;
            config.http.maxRequestSize = 32_768;
        });
        new PresenceHttp(service, clock).register(app);
        return app;
    }

    private static String setting(String name, String defaultValue) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? defaultValue : value;
    }
}
