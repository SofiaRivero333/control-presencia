package software.ulpgc.presence.domain;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public record WorkSchedule(long id, String name, Kind kind, Set<DayOfWeek> days,
                           List<ShiftPart> parts, String post) {
    public enum Kind { CONTINUOUS, SPLIT, SHIFT, GUARD }

    public WorkSchedule {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Indica el nombre del horario.");
        if (days.isEmpty()) throw new IllegalArgumentException("Selecciona al menos un día.");
        if (kind == Kind.SPLIT ? parts.size() < 2 : parts.size() != 1)
            throw new IllegalArgumentException("Usa dos o más tramos para un horario partido y uno para el resto.");
        if ((kind == Kind.CONTINUOUS || kind == Kind.SPLIT) && parts.stream().anyMatch(ShiftPart::overnight))
            throw new IllegalArgumentException("Selecciona turno o guardia para un tramo que cruza medianoche.");
        if (kind == Kind.GUARD && (post == null || post.isBlank()))
            throw new IllegalArgumentException("Indica qué puesto cubre la guardia.");
        name = name.strip();
        post = kind == Kind.GUARD ? post.strip() : null;
        days = Set.copyOf(days);
        parts = parts.stream().sorted(Comparator.comparing(ShiftPart::start)).toList();
        for (int i = 1; i < parts.size(); i++) {
            if (!parts.get(i - 1).end().isBefore(parts.get(i).start()))
                throw new IllegalArgumentException("Deja una pausa entre los tramos del horario partido.");
        }
    }

    public List<TimeRange> on(LocalDate date, ZoneId zone) {
        return days.contains(date.getDayOfWeek()) ? partsOn(date, zone) : List.of();
    }

    public List<TimeRange> partsOn(LocalDate date, ZoneId zone) {
        return parts.stream().map(part -> part.on(date, zone)).flatMap(Optional::stream).toList();
    }
}
