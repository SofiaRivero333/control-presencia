package software.ulpgc.presence.frontend;

import software.ulpgc.presence.contract.Api;

import javax.swing.*;
import java.time.LocalDate;
import java.util.List;

final class AssignmentsPanel extends JPanel {
    private static final String[] COLUMNS = {"Persona", "Horario", "Desde", "Hasta"};
    private final JComboBox<Ui.Choice> person = new JComboBox<>();
    private final JComboBox<Ui.Choice> schedule = new JComboBox<>();
    private final JTable assignments = Ui.table();

    AssignmentsPanel(PresenceClient client, LocalDate today, JLabel message, Runnable refresh) {
        person.setName("asignacion-persona");
        schedule.setName("asignacion-horario");
        assignments.setName("asignaciones-tabla");
        Ui.rows(assignments, COLUMNS, List.of());

        JTextField from = new JTextField(today.toString(), 10);
        JTextField until = new JTextField(today.plusDays(30).toString(), 10);
        JButton save = new JButton("Guardar asignación");
        save.addActionListener(event -> {
            try {
                long personId = Ui.requiredId(person, "Selecciona una persona.");
                long scheduleId = Ui.requiredId(schedule, "Selecciona un horario.");
                var data = new Api.AssignmentInput(personId, scheduleId,
                        Ui.readDate(from).toString(), Ui.readDate(until).toString());
                Ui.save(save, message, () -> client.assign(data), "Asignación guardada.", refresh);
            } catch (IllegalArgumentException error) {
                Ui.message(message, error.getMessage(), true);
            }
        });

        JPanel form = Ui.column(Ui.row(Ui.label("Persona", person), person, Ui.label("Horario", schedule), schedule),
                Ui.row(Ui.label("Desde (AAAA-MM-DD)", from), from, Ui.label("Hasta", until), until, save));
        Ui.formAndTable(this, form, assignments);
    }

    void showAssignments(List<Api.Assignment> data, List<Ui.Choice> people, List<Ui.Choice> schedules) {
        Ui.choices(person, people, people.isEmpty() ? "Sin personas" : null);
        Ui.choices(schedule, schedules, "Selecciona un horario");

        var rows = data.stream().map(assignment -> new Object[]{
                Ui.choiceLabel(people, assignment.personId()), Ui.choiceLabel(schedules, assignment.scheduleId()),
                Ui.date(assignment.from()), Ui.date(assignment.until())}).toList();
        Ui.rows(assignments, COLUMNS, rows);
    }
}