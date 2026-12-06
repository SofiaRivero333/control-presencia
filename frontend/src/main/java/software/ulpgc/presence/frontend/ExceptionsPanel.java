package software.ulpgc.presence.frontend;

import software.ulpgc.presence.contract.Api;

import javax.swing.*;
import java.time.LocalDate;
import java.util.List;

final class ExceptionsPanel extends JPanel {
    private static final String[] COLUMNS = {"Persona", "Fecha", "Horario", "Motivo"};
    private final JComboBox<Ui.Choice> person = new JComboBox<>();
    private final JComboBox<Ui.Choice> schedule = new JComboBox<>();
    private final JTable exceptions = Ui.table();

    ExceptionsPanel(PresenceClient client, LocalDate today, JLabel message, Runnable refresh) {
        person.setName("excepcion-persona");
        exceptions.setName("excepciones-tabla");
        Ui.rows(exceptions, COLUMNS, List.of());

        JTextField date = new JTextField(today.plusDays(1).toString(), 10);
        JTextField reason = new JTextField(24);
        reason.setName("excepcion-motivo");
        JButton save = new JButton("Guardar excepción");
        save.addActionListener(event -> {
            try {
                long personId = Ui.requiredId(person, "Selecciona una persona.");
                long scheduleId = Ui.selectedId(schedule);
                Long replacement = scheduleId == 0 ? null : scheduleId;
                var data = new Api.ExceptionInput(personId, Ui.readDate(date).toString(), replacement,
                        reason.getText().strip());
                Ui.save(save, message, () -> client.setException(data), "Excepción guardada.", refresh);
            } catch (IllegalArgumentException error) {
                Ui.message(message, error.getMessage(), true);
            }
        });

        JPanel form = Ui.column(Ui.row(Ui.label("Persona", person), person, Ui.label("Fecha (AAAA-MM-DD)", date), date),
                Ui.row(Ui.label("Horario de ese día", schedule), schedule),
                Ui.row(Ui.label("Motivo", reason), reason, save));
        Ui.formAndTable(this, form, exceptions);
    }

    void showExceptions(List<Api.Exception> data, List<Ui.Choice> people, List<Ui.Choice> schedules) {
        Ui.choices(person, people, people.isEmpty() ? "Sin personas" : null);
        Ui.choices(schedule, schedules, "Día libre");

        var rows = data.stream().map(exception -> new Object[]{
                Ui.choiceLabel(people, exception.personId()), Ui.date(exception.date()),
                exception.scheduleId() == null ? "Día libre" : Ui.choiceLabel(schedules, exception.scheduleId()),
                exception.reason()}).toList();
        Ui.rows(exceptions, COLUMNS, rows);
    }
}