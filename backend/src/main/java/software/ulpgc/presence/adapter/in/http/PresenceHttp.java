package software.ulpgc.presence.adapter.in.http;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.Strictness;
import io.javalin.Javalin;
import io.javalin.http.Context;
import software.ulpgc.presence.application.Problem;
import software.ulpgc.presence.application.port.in.PresenceUseCases;
import software.ulpgc.presence.contract.Api;
import software.ulpgc.presence.domain.CalendarException;
import software.ulpgc.presence.domain.Punch;
import software.ulpgc.presence.domain.ShiftPart;
import software.ulpgc.presence.domain.WorkSchedule;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class PresenceHttp {
    private final Gson gson = new GsonBuilder().setStrictness(Strictness.STRICT).serializeNulls().create();
    private final PresenceUseCases service;
    private final Clock clock;

    public PresenceHttp(PresenceUseCases service, Clock clock) {
        this.service = service;
        this.clock = clock;
    }

    public void register(Javalin app) {
        app.get("/api/config", ctx -> json(ctx, new Api.Config(clock.getZone().getId(), LocalDate.now(clock).toString())));
        app.get("/api/personas", ctx -> json(ctx, service.people().stream().map(ApiMapper::person).toList()));
        app.post("/api/personas", ctx -> create(ctx, Api.PersonInput.class,
                input -> ApiMapper.person(service.addPerson(input.name()))));
        app.get("/api/personas/{id}/presencia", ctx -> json(ctx, ApiMapper.current(service.current(
                id(Long.valueOf(ctx.pathParam("id")), "persona")))));
        app.post("/api/fichajes", ctx -> create(ctx, Api.PunchInput.class, input -> ApiMapper.punch(service.punch(
                id(input.personId(), "persona"), Punch.Type.valueOf(field(input.type(), "tipo")), input.origin()))));
        app.get("/api/horarios", ctx -> json(ctx, service.schedules().stream().map(ApiMapper::schedule).toList()));
        app.post("/api/horarios", ctx -> create(ctx, Api.ScheduleInput.class,
                input -> ApiMapper.schedule(service.addSchedule(schedule(input)))));
        app.get("/api/asignaciones", ctx -> json(ctx, service.assignments().stream().map(ApiMapper::assignment).toList()));
        app.post("/api/asignaciones", ctx -> create(ctx, Api.AssignmentInput.class,
                input -> ApiMapper.assignment(service.assign(id(input.personId(), "persona"), id(input.scheduleId(), "horario"),
                        date(input.from()), date(input.until())))));
        app.get("/api/excepciones", ctx -> json(ctx, service.exceptions().stream().map(ApiMapper::exception).toList()));
        app.put("/api/excepciones", ctx -> {
            Api.ExceptionInput input = body(ctx, Api.ExceptionInput.class);
            Long scheduleId = input.scheduleId() == null ? null : id(input.scheduleId(), "horario");
            json(ctx, ApiMapper.exception(service.setException(new CalendarException(id(input.personId(), "persona"),
                    date(input.date()), scheduleId, input.reason()))));
        });
        app.get("/api/consultas", ctx -> {
            String person = ctx.queryParam("persona");
            Long personId = person == null ? null : id(Long.valueOf(person), "persona");
            json(ctx, service.report(personId, date(ctx.queryParam("desde")), date(ctx.queryParam("hasta")))
                    .stream().map(ApiMapper::daily).toList());
        });
        app.get("/api/cobertura", ctx -> json(ctx, service.coverage(date(ctx.queryParam("desde")), date(ctx.queryParam("hasta")))
                .stream().map(ApiMapper::gap).toList()));
        app.get("/api/auditoria", ctx -> json(ctx, service.audit().stream().map(ApiMapper::audit).toList()));
        registerErrors(app);
    }

    private void registerErrors(Javalin app) {
        app.exception(Problem.class, (problem, ctx) -> {
            int status = switch (problem.category()) {
                case INVALID -> 400;
                case NOT_FOUND -> 404;
                case CONFLICT -> 409;
            };
            json(ctx.status(status), new Api.Error(problem.code(), problem.getMessage()));
        });
        app.exception(JsonParseException.class, (exception, ctx) ->
                json(ctx.status(400), new Api.Error("INVALID_JSON", "El cuerpo JSON no es válido.")));
        app.exception(DateTimeParseException.class, (exception, ctx) ->
                json(ctx.status(400), new Api.Error("INVALID_DATE_TIME", "Usa fechas AAAA-MM-DD y horas HH:mm.")));
        app.exception(IllegalArgumentException.class, (exception, ctx) ->
                json(ctx.status(400), new Api.Error("INVALID_FIELD", exception.getMessage())));
        app.exception(Exception.class, (exception, ctx) -> {
            System.getLogger(PresenceHttp.class.getName()).log(System.Logger.Level.ERROR, "Error procesando la petición.", exception);
            json(ctx.status(500), new Api.Error("INTERNAL_ERROR", "No se pudo completar la operación."));
        });
        app.error(404, "application/json", ctx -> {
            if (ctx.result() == null || ctx.result().isBlank()) {
                json(ctx, new Api.Error("ROUTE_NOT_FOUND", "La operación solicitada no existe."));
            }
        });
    }

    private WorkSchedule schedule(Api.ScheduleInput input) {
        if (input.days() == null || input.parts() == null)
            throw new IllegalArgumentException("Indica los días y los tramos del horario.");
        var days = input.days().stream().map(day -> DayOfWeek.valueOf(field(day, "día"))).collect(Collectors.toSet());
        var parts = input.parts().stream().map(part -> {
            if (part == null) throw new IllegalArgumentException("Faltan datos en un tramo.");
            return new ShiftPart(time(part.start()), time(part.end()));
        }).toList();
        return new WorkSchedule(0, input.name(), WorkSchedule.Kind.valueOf(field(input.kind(), "tipo de horario")),
                days, parts, input.post());
    }

    private long id(Long id, String field) {
        if (id == null || id < 1) throw new IllegalArgumentException("Identificador de " + field + " inválido.");
        return id;
    }

    private LocalDate date(String value) {
        String date = field(value, "fecha");
        if (!date.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}"))
            throw new IllegalArgumentException("Usa el formato de fecha AAAA-MM-DD.");
        return LocalDate.parse(date);
    }

    private LocalTime time(String value) {
        String time = field(value, "hora del tramo");
        if (!time.matches("[0-9]{2}:[0-9]{2}")) throw new IllegalArgumentException("Usa el formato de hora HH:mm.");
        return LocalTime.parse(time);
    }

    private String field(String value, String name) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Campo obligatorio: " + name + ".");
        return value;
    }

    private <T> T body(Context ctx, Class<T> target) {
        T parsed = gson.fromJson(ctx.body(), target);
        if (parsed == null) throw new IllegalArgumentException("Envía un cuerpo JSON con los campos requeridos.");
        return parsed;
    }

    private <T> void create(Context ctx, Class<T> inputType, Function<T, ?> operation) {
        Object result = operation.apply(body(ctx, inputType));
        json(ctx.status(201), result);
    }

    private void json(Context ctx, Object data) {
        ctx.contentType("application/json; charset=utf-8").header("Cache-Control", "no-store").result(gson.toJson(data));
    }
}