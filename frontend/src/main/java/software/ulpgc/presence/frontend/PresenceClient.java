package software.ulpgc.presence.frontend;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import software.ulpgc.presence.contract.Api;

import java.io.IOException;
import java.lang.reflect.Type;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

final class PresenceClient {
    private final String base;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
    private final Gson gson = new GsonBuilder().serializeNulls().create();

    PresenceClient(String server) {
        this.base = server.replaceFirst("/+$", "") + "/api";
    }

    Api.Config config() throws IOException, InterruptedException {
        return request("GET", "/config", null, Api.Config.class);
    }

    List<Api.Person> people() throws IOException, InterruptedException {
        return list("/personas", Api.Person.class);
    }

    Api.Current current(long personId) throws IOException, InterruptedException {
        return request("GET", "/personas/" + personId + "/presencia", null, Api.Current.class);
    }

    Api.Punch punch(long personId, String type) throws IOException, InterruptedException {
        return request("POST", "/fichajes", new Api.PunchInput(personId, type, "SWING"), Api.Punch.class);
    }

    List<Api.Daily> daily(LocalDate from, LocalDate until, long personId) throws IOException, InterruptedException {
        String query = period(from, until);
        if (personId != 0) query += "&persona=" + personId;
        return list("/consultas" + query, Api.Daily.class);
    }

    List<Api.Gap> coverage(LocalDate from, LocalDate until) throws IOException, InterruptedException {
        return list("/cobertura" + period(from, until), Api.Gap.class);
    }

    List<Api.Audit> audit() throws IOException, InterruptedException {
        return list("/auditoria", Api.Audit.class);
    }

    List<Api.Schedule> schedules() throws IOException, InterruptedException {
        return list("/horarios", Api.Schedule.class);
    }

    List<Api.Assignment> assignments() throws IOException, InterruptedException {
        return list("/asignaciones", Api.Assignment.class);
    }

    List<Api.Exception> exceptions() throws IOException, InterruptedException {
        return list("/excepciones", Api.Exception.class);
    }

    Api.Person createPerson(String name) throws IOException, InterruptedException {
        return request("POST", "/personas", new Api.PersonInput(name), Api.Person.class);
    }

    Api.Schedule createSchedule(Api.ScheduleInput data) throws IOException, InterruptedException {
        return request("POST", "/horarios", data, Api.Schedule.class);
    }

    Api.Assignment assign(Api.AssignmentInput data) throws IOException, InterruptedException {
        return request("POST", "/asignaciones", data, Api.Assignment.class);
    }

    Api.Exception setException(Api.ExceptionInput data) throws IOException, InterruptedException {
        return request("PUT", "/excepciones", data, Api.Exception.class);
    }

    private String period(LocalDate from, LocalDate until) {
        return "?desde=" + from + "&hasta=" + until;
    }

    private <T> List<T> list(String path, Class<T> element) throws IOException, InterruptedException {
        Type listType = TypeToken.getParameterized(List.class, element).getType();
        return request("GET", path, null, listType);
    }

    private <T> T request(String method, String path, Object data, Type type) throws IOException, InterruptedException {
        var request = HttpRequest.newBuilder(URI.create(base + path))
                .header("Accept", "application/json")
                .timeout(Duration.ofSeconds(10));
        if (data == null) {
            request.GET();
        } else {
            request.header("Content-Type", "application/json")
                    .method(method, HttpRequest.BodyPublishers.ofString(gson.toJson(data)));
        }

        HttpResponse<String> response;
        try {
            response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
        } catch (IOException failure) {
            throw new IOException("No se pudo conectar con el backend. Comprueba que BackendMain está en ejecución.", failure);
        }

        try {
            if (response.statusCode() >= 400) {
                Api.Error error = gson.fromJson(response.body(), Api.Error.class);
                throw new IOException(error != null && error.message() != null
                        ? error.message() : "La API respondió con el estado " + response.statusCode() + ".");
            }
            T result = gson.fromJson(response.body(), type);
            if (result == null) throw new IOException("La API devolvió una respuesta vacía.");
            return result;
        } catch (JsonParseException failure) {
            throw new IOException("La API devolvió una respuesta que no se pudo leer.", failure);
        }
    }
}
