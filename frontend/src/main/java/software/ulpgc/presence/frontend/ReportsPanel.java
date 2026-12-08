package software.ulpgc.presence.frontend;

import software.ulpgc.presence.contract.Api;

import javax.swing.*;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import java.util.stream.Collectors;

final class ReportsPanel extends JPanel {
    private final PresenceClient client;
    private final ZoneId zone;
    private final JComboBox<Ui.Choice> people = new JComboBox<>();
    private final JTextField from = new JTextField(10);
    private final JTextField until = new JTextField(10);
    private final JCheckBox incidents = new JCheckBox("Solo incidencias");
    private final JButton attendance = new JButton("Consultar");
    private final JButton chartButton = new JButton("Ver gráfica");
    private final JButton coverage = new JButton("Ver huecos de guardia");
    private final JButton audit = new JButton("Historial de cambios");
    private final JLabel title = new JLabel("Fichajes");
    private final JLabel message = new JLabel(" ");
    private final JTable table = Ui.table();
    private final AttendanceChartPanel chart = new AttendanceChartPanel();
    private final CardLayout resultLayout = new CardLayout();
    private final JPanel results = new JPanel(resultLayout);
    private boolean loadingPeople;

    ReportsPanel(PresenceClient client, ZoneId zone, LocalDate today) {
        this.client = client;
        this.zone = zone;
        setLayout(new BorderLayout(0, 8));
        setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));

        people.setName("consultas-persona");
        people.setPrototypeDisplayValue(new Ui.Choice(0, "Persona de ejemplo  "));
        Ui.choices(people, List.of(), "Todas");
        from.setName("consultas-desde");
        until.setName("consultas-hasta");
        from.setText(today.minusDays(1).toString());
        until.setText(today.toString());
        table.setName("consultas-tabla");
        message.setName("consultas-mensaje");

        JPanel top = new JPanel(new GridLayout(0, 1, 0, 2));
        top.add(Ui.row(Ui.heading("Consultas")));
        top.add(Ui.row(label("Persona", people), people, label("Desde", from), from, label("Hasta", until), until));
        top.add(Ui.row(incidents, attendance, chartButton, coverage, audit));
        top.add(Ui.row(title));
        add(top, BorderLayout.NORTH);
        results.add(new JScrollPane(table), "table");
        results.add(chart, "chart");
        add(results, BorderLayout.CENTER);
        add(message, BorderLayout.SOUTH);

        attendance.addActionListener(event -> report(Report.ATTENDANCE));
        chartButton.addActionListener(event -> report(Report.CHART));
        coverage.addActionListener(event -> report(Report.COVERAGE));
        audit.addActionListener(event -> show(this::auditReport));
    }

    void loadPeople() {
        if (loadingPeople) return;
        loadingPeople = true;
        Ui.run(client::people, found -> Ui.choices(people, Ui.people(found), "Todas"),
                error -> Ui.message(message, error, true), () -> loadingPeople = false);
    }

    private void report(Report report) {
        try {
            LocalDate start = Ui.readDate(from);
            LocalDate end = Ui.readDate(until);
            if (end.isBefore(start)) throw new IllegalArgumentException("La fecha final debe ser posterior o igual a la inicial.");
            switch (report) {
                case ATTENDANCE -> {
                    long personId = Ui.selectedId(people);
                    boolean only = incidents.isSelected();
                    show(() -> attendanceReport(start, end, personId, only));
                }
                case CHART -> chartReport(start, end);
                case COVERAGE -> show(() -> coverageReport(start, end));
            }
        } catch (IllegalArgumentException error) {
            Ui.message(message, error.getMessage(), true);
        }
    }

    private void chartReport(LocalDate start, LocalDate end) {
        Ui.Choice person = (Ui.Choice) people.getSelectedItem();
        long personId = person == null ? 0 : person.id();
        String heading = personId == 0 ? "Comparación de horas" : "Horas de " + person.label();
        load(() -> client.daily(start, end, personId), days -> {
            title.setText(heading + " · " + Ui.date(start.toString()) + " – " + Ui.date(end.toString()));
            if (personId == 0) chart.showPeople(days);
            else chart.showDays(days);
            resultLayout.show(results, "chart");
            Ui.message(message, days.isEmpty() ? "No hay datos para estas fechas." : "", false);
        });
    }

    private Result attendanceReport(LocalDate from, LocalDate until, long personId, boolean only) throws Exception {
        List<Object[]> rows = client.daily(from, until, personId).stream()
                .filter(row -> !only || !row.incidents().isEmpty())
                .sorted(Comparator.comparing(Api.Daily::date).reversed().thenComparing(row -> row.person().name()))
                .map(row -> new Object[]{row.person().name(), Ui.date(row.date()), row.schedule(),
                        punchTimes(row.punches(), "IN"), punchTimes(row.punches(), "OUT"),
                        Ui.minutes(row.workedMinutes()) + " / " + Ui.minutes(row.expectedMinutes()),
                        row.incidents().isEmpty() ? state(row.state()) : String.join(" · ", row.incidents())})
                .toList();
        return new Result("Fichajes", new String[]{"Persona", "Fecha", "Horario", "Entrada", "Salida",
                "Trabajado / previsto", "Estado e incidencias"}, rows, "No hay registros para estos filtros.");
    }

    private String punchTimes(List<Api.Punch> punches, String type) {
        return punches.stream().filter(punch -> punch.type().equals(type))
                .map(punch -> Ui.time(punch.at(), zone) + " · " + punch.origin())
                .collect(Collectors.joining(", "));
    }

    private Result coverageReport(LocalDate from, LocalDate until) throws Exception {
        List<Object[]> rows = client.coverage(from, until).stream()
                .map(gap -> new Object[]{gap.post(), Ui.dateTime(gap.start(), zone), Ui.dateTime(gap.end(), zone),
                        gap.minutes() == 0 ? "< 1 min" : Ui.minutes(gap.minutes())})
                .toList();
        return new Result("Huecos de guardia", new String[]{"Puesto sin cubrir", "Desde", "Hasta", "Duración"},
                rows, "No hay huecos en la cobertura planificada de esas fechas.");
    }

    private Result auditReport() throws Exception {
        List<Object[]> rows = client.audit().stream().map(event -> new Object[]{
                Ui.dateTime(event.at(), zone), action(event.action()), event.subject(), event.detail()}).toList();
        return new Result("Historial de cambios", new String[]{"Fecha", "Operación", "Registro", "Detalle"},
                rows, "Todavía no hay cambios registrados.");
    }

    private void show(Callable<Result> query) {
        load(query, result -> {
            title.setText(result.title());
            Ui.rows(table, result.columns(), result.rows());
            resultLayout.show(results, "table");
            Ui.message(message, result.rows().isEmpty() ? result.empty() : "", false);
        });
    }

    private <T> void load(Callable<T> query, Consumer<T> display) {
        setButtons(false);
        Ui.message(message, "Consultando…", false);
        Ui.run(query, display, error -> Ui.message(message, error, true), () -> setButtons(true));
    }

    private void setButtons(boolean enabled) {
        attendance.setEnabled(enabled);
        chartButton.setEnabled(enabled);
        coverage.setEnabled(enabled);
        audit.setEnabled(enabled);
    }

    private JLabel label(String text, JComponent view) {
        JLabel label = new JLabel(text);
        label.setLabelFor(view);
        return label;
    }

    private String state(String state) {
        return switch (state) {
            case "NOT_SCHEDULED" -> "Sin jornada";
            case "PENDING" -> "Pendiente";
            case "PRESENT" -> "Presente";
            case "EXIT_PENDING" -> "Salida pendiente";
            case "ABSENT" -> "Ausencia";
            case "INCIDENT" -> "Incidencia";
            case "COMPLETE" -> "Completa";
            default -> state;
        };
    }

    private String action(String action) {
        return switch (action) {
            case "PUNCH_IN" -> "Entrada";
            case "PUNCH_OUT" -> "Salida";
            case "PERSON_CREATED" -> "Persona creada";
            case "SCHEDULE_CREATED" -> "Horario creado";
            case "ASSIGNMENT_CREATED" -> "Horario asignado";
            case "EXCEPTION_SAVED" -> "Excepción guardada";
            case "DEMO_LOADED" -> "Datos de ejemplo";
            default -> action;
        };
    }

    private enum Report { ATTENDANCE, CHART, COVERAGE }

    private record Result(String title, String[] columns, List<Object[]> rows, String empty) {}
}