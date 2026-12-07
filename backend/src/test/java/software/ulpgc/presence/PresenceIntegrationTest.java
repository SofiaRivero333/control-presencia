package software.ulpgc.presence;

import com.google.gson.JsonParser;
import io.javalin.Javalin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import software.ulpgc.presence.adapter.out.sqlite.SqlitePresenceStore;
import software.ulpgc.presence.application.Problem;
import software.ulpgc.presence.application.service.PresenceService;
import software.ulpgc.presence.domain.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.*;
import java.util.EnumSet;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

final class PresenceIntegrationTest {
    private static final ZoneId CANARY = ZoneId.of("Atlantic/Canary");
    private static final LocalDate MONDAY = LocalDate.parse("2026-12-07");
    @TempDir Path temp;
    private Javalin app;
    private final HttpClient http = HttpClient.newHttpClient();

    @AfterEach
    void stop() {
        if (app != null) app.stop();
    }

    @Test
    void apiPersistsPunchesAndReportsAfterRestart() throws Exception {
        Path file = temp.resolve("presence.db");
        var clock = new TestClock("2026-12-07T08:12:00Z");
        start(file, clock);
        var created = request("POST", "/api/personas", """
                {"name":"Persona de prueba"}
                """);
        assertEquals(201, created.status());
        assertEquals(400, request("POST", "/api/personas", "{").status());
        var schedule = request("POST", "/api/horarios", """
                {"name":"Oficina","kind":"CONTINUOUS","days":["MONDAY"],
                 "parts":[{"start":"08:00","end":"16:00"}]}
                """);
        assertEquals(201, schedule.status());
        assertEquals(409, request("POST", "/api/fichajes", punch(1, "OUT")).status());
        assertEquals("NO_SCHEDULE", request("POST", "/api/fichajes", punch(1, "IN")).field("code"));
        assertEquals("PERSON_NOT_FOUND", request("POST", "/api/fichajes", punch(99, "IN")).field("code"));
        assertEquals(201, request("POST", "/api/asignaciones", """
                {"personId":1,"scheduleId":1,"from":"2026-12-07","until":"2026-12-07"}
                """).status());
        assertEquals("ASSIGNMENT_OVERLAP", request("POST", "/api/asignaciones", """
                {"personId":1,"scheduleId":1,"from":"2026-12-07","until":"2026-12-07"}
                """).field("code"));
        assertEquals(201, request("POST", "/api/fichajes", punch(1, "IN")).status());
        assertEquals("DUPLICATE_PUNCH", request("POST", "/api/fichajes", punch(1, "IN")).field("code"));
        assertTrue(JsonParser.parseString(request("GET", "/api/personas/1/presencia", null).body())
                .getAsJsonObject().get("present").getAsBoolean());

        clock.set("2026-12-07T16:00:00Z");
        assertEquals(201, request("POST", "/api/fichajes", punch(1, "OUT")).status());
        app.stop();
        start(file, clock);
        Response report = request("GET", "/api/consultas?persona=1&desde=2026-12-07&hasta=2026-12-07", null);
        assertEquals(200, report.status());
        var row = JsonParser.parseString(report.body()).getAsJsonArray().get(0).getAsJsonObject();
        assertEquals(468, row.get("workedMinutes").getAsLong());
        assertEquals(12, row.get("lateMinutes").getAsLong());
        assertEquals(2, row.getAsJsonArray("punches").size());
        assertEquals("PRUEBA", row.getAsJsonArray("punches").get(0).getAsJsonObject().get("origin").getAsString());
        assertEquals(5, JsonParser.parseString(request("GET", "/api/auditoria", null).body()).getAsJsonArray().size());
        clock.set("2026-12-08T08:00:00Z");
        assertEquals("OUTSIDE_PERIOD", request("POST", "/api/fichajes", punch(1, "IN")).field("code"));
        assertEquals(400, request("GET", "/api/consultas?desde=2026-12-01&hasta=2027-02-01", null).status());
    }

    @Test
    void apiExposesConfigurationIndependently() throws Exception {
        var clock = new TestClock("2026-12-07T08:12:00Z");
        start(temp.resolve("presence.db"), clock);
        Response config = request("GET", "/api/config", null);
        assertEquals(200, config.status());
        assertEquals("Atlantic/Canary", config.field("zone"));
        assertEquals("2026-12-07", config.field("date"));
    }

    @Test
    void concurrentEntriesYieldOneStoredEvent() {
        var clock = new TestClock("2026-12-07T10:00:00Z");
        var service = service(clock);
        service.addPerson("Prueba simultánea");
        service.addSchedule(schedule("Corrido", WorkSchedule.Kind.CONTINUOUS, null, "08:00", "16:00"));
        service.assign(1, 1, MONDAY, MONDAY);
        var first = CompletableFuture.supplyAsync(() -> attemptEntry(service));
        var second = CompletableFuture.supplyAsync(() -> attemptEntry(service));
        assertEquals(1, List.of(first.join(), second.join()).stream().filter(Boolean::booleanValue).count());
        assertEquals(1, service.current(1).punches().size());
    }

    @Test
    void splitScheduleCountsOnlyRecordedSessionsAndSupportsFutureException() {
        var clock = new TestClock("2026-12-07T10:00:00Z");
        var service = service(clock);
        service.addPerson("Prueba jornada partida");
        service.addSchedule(new WorkSchedule(0, "Restaurante", WorkSchedule.Kind.SPLIT,
                EnumSet.allOf(DayOfWeek.class), List.of(part("10:00", "14:00"), part("17:00", "21:00")), null));
        service.assign(1, 1, MONDAY, MONDAY.plusDays(1));
        service.setException(new CalendarException(1, MONDAY.plusDays(1), null, "Día libre"));
        service.setException(new CalendarException(1, MONDAY.plusDays(1), null, "Festivo"));
        assertTrue(service.audit().getFirst().detail().contains("Día libre"));
        service.punch(1, Punch.Type.IN, "PRUEBA");
        clock.set("2026-12-07T14:00:00Z");
        service.punch(1, Punch.Type.OUT, "PRUEBA");
        clock.set("2026-12-07T17:00:00Z");
        service.punch(1, Punch.Type.IN, "PRUEBA");
        clock.set("2026-12-07T20:45:00Z");
        service.punch(1, Punch.Type.OUT, "PRUEBA");
        clock.set("2026-12-07T21:00:00Z");
        var report = service.report(1L, MONDAY, MONDAY.plusDays(1));
        assertEquals(465, report.getFirst().assessment().workedMinutes());
        assertEquals(15, report.getFirst().assessment().earlyMinutes());
        assertEquals(AttendanceRules.State.NOT_SCHEDULED, report.getLast().assessment().state());
    }

    @Test
    void handoverGapAppearsOnlyWhenPostWasUncovered() {
        assertHandover("2026-12-08T06:00:00Z", 18);
    }

    @Test
    void nightGuardStayingUntilReliefArrivesPreventsGap() {
        assertHandover("2026-12-08T06:18:00Z", 0);
    }

    @Test
    void scheduleHandlesDaylightSavingJump() {
        LocalDate change = LocalDate.parse("2026-03-29");
        assertEquals(120, part("00:00", "03:00").on(change, CANARY).orElseThrow().duration().toMinutes());
        assertTrue(part("01:15", "01:45").on(change, CANARY).isEmpty());
    }

    private void assertHandover(String nightExit, int expectedGap) {
        var clock = new TestClock("2026-12-07T21:45:00Z");
        var service = service(clock);
        service.addPerson("Guardia noche");
        service.addPerson("Guardia mañana");
        service.addSchedule(schedule("Noche", WorkSchedule.Kind.GUARD, "Urgencias", "22:00", "06:00"));
        service.addSchedule(schedule("Mañana", WorkSchedule.Kind.GUARD, "Urgencias", "06:00", "14:00"));
        service.assign(1, 1, MONDAY, MONDAY);
        service.assign(2, 2, MONDAY.plusDays(1), MONDAY.plusDays(1));
        clock.set("2026-12-07T22:00:00Z");
        service.punch(1, Punch.Type.IN, "PRUEBA");
        clock.set(nightExit);
        Punch exit = service.punch(1, Punch.Type.OUT, "PRUEBA");
        assertEquals(MONDAY, exit.workDate());
        clock.set("2026-12-08T06:18:00Z");
        service.punch(2, Punch.Type.IN, "PRUEBA");
        clock.set("2026-12-08T14:00:00Z");
        service.punch(2, Punch.Type.OUT, "PRUEBA");
        var gaps = service.coverage(MONDAY, MONDAY.plusDays(1));
        if (expectedGap == 0) {
            assertTrue(gaps.isEmpty());
        } else {
            assertEquals(1, gaps.size());
            assertEquals("Urgencias", gaps.getFirst().post());
            assertEquals(expectedGap, gaps.getFirst().range().duration().toMinutes());
        }
        assertEquals(18, service.report(2L, MONDAY.plusDays(1), MONDAY.plusDays(1))
                .getFirst().assessment().lateMinutes());
    }

    private static boolean attemptEntry(PresenceService service) {
        try {
            service.punch(1, Punch.Type.IN, "PRUEBA");
            return true;
        } catch (Problem problem) {
            assertEquals("DUPLICATE_PUNCH", problem.code());
            return false;
        }
    }

    private PresenceService service(Clock clock) {
        return new PresenceService(new SqlitePresenceStore(temp.resolve("test.db")), clock);
    }

    private void start(Path file, Clock clock) {
        app = BackendMain.createApp(new PresenceService(new SqlitePresenceStore(file), clock), clock)
                .start("127.0.0.1", 0);
    }

    private Response request(String method, String path, String data) throws Exception {
        var body = data == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(data);
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + app.port() + path))
                .header("Content-Type", "application/json").method(method, body).build();
        var result = http.send(request, HttpResponse.BodyHandlers.ofString());
        return new Response(result.statusCode(), result.body());
    }

    private String punch(long personId, String type) {
        return """
                {"personId":%d,"type":"%s","origin":"PRUEBA"}
                """.formatted(personId, type);
    }

    private static WorkSchedule schedule(String name, WorkSchedule.Kind kind, String post, String from, String to) {
        return new WorkSchedule(0, name, kind, EnumSet.allOf(DayOfWeek.class), List.of(part(from, to)), post);
    }

    private static ShiftPart part(String from, String to) {
        return new ShiftPart(LocalTime.parse(from), LocalTime.parse(to));
    }

    private record Response(int status, String body) {
        String field(String field) {
            return JsonParser.parseString(body).getAsJsonObject().get(field).getAsString();
        }
    }

    private static final class TestClock extends Clock {
        private Instant current;

        TestClock(String time) { set(time); }
        void set(String time) { current = Instant.parse(time); }
        @Override public ZoneId getZone() { return CANARY; }
        @Override public Clock withZone(ZoneId zone) { return Clock.fixed(current, zone); }
        @Override public Instant instant() { return current; }
    }
}