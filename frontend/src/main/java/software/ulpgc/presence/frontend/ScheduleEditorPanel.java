package software.ulpgc.presence.frontend;

import software.ulpgc.presence.contract.Api;

import javax.swing.*;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.stream.Collectors;

final class ScheduleEditorPanel extends JPanel {
    private static final String[] COLUMNS = {"Horario", "Tipo", "Días", "Tramos", "Puesto"};
    private final JTextField scheduleName = new JTextField(22);
    private final JComboBox<Kind> kind = new JComboBox<>(Kind.values());
    private final JTextField guardPost = new JTextField(18);
    private final JPanel guardRow = Ui.row(Ui.label("Puesto", guardPost), guardPost);
    private final EnumMap<DayOfWeek, JCheckBox> weekdays = new EnumMap<>(DayOfWeek.class);
    private final JPanel partRows = Ui.column();
    private final List<PartFields> parts = new ArrayList<>();
    private final JButton addPart = new JButton("Añadir tramo");
    private final JButton removePart = new JButton("Quitar último");
    private final JTable schedules = Ui.table();

    ScheduleEditorPanel(PresenceClient client, JLabel message, Runnable refresh) {
        scheduleName.setName("horario-nombre");
        kind.setName("horario-tipo");
        guardPost.setName("horario-puesto");
        schedules.setName("horarios-tabla");
        Ui.rows(schedules, COLUMNS, List.of());

        JButton save = new JButton("Guardar horario");
        save.addActionListener(event -> {
            Api.ScheduleInput data = readSchedule();
            Ui.save(save, message, () -> client.createSchedule(data), "Horario guardado.", refresh);
        });

        addPart("08:00", "16:00");
        kind.addActionListener(event -> adjustParts());
        addPart.addActionListener(event -> {
            addPart("", "");
            adjustParts();
        });
        removePart.addActionListener(event -> {
            removePart();
            adjustParts();
        });
        adjustParts();

        JPanel form = Ui.column(Ui.row(Ui.label("Nombre", scheduleName), scheduleName, Ui.label("Tipo", kind), kind),
                guardRow, weekdaysRow(), partRows, Ui.row(addPart, removePart, save));
        Ui.formAndTable(this, form, schedules);
    }

    private JPanel weekdaysRow() {
        JPanel days = Ui.row(new JLabel("Días de inicio"));
        for (DayOfWeek day : DayOfWeek.values()) {
            var checkbox = new JCheckBox(shortDay(day), day.getValue() <= 5);
            weekdays.put(day, checkbox);
            days.add(checkbox);
        }
        return days;
    }

    private Api.ScheduleInput readSchedule() {
        Kind selected = (Kind) kind.getSelectedItem();
        List<String> days = weekdays.entrySet().stream().filter(entry -> entry.getValue().isSelected())
                .map(entry -> entry.getKey().name()).toList();
        List<Api.Part> ranges = parts.stream()
                .map(part -> new Api.Part(part.start().getText().strip(), part.end().getText().strip())).toList();
        return new Api.ScheduleInput(scheduleName.getText().strip(), selected.name(), days,
                ranges, guardPost.getText().strip());
    }

    private void addPart(String start, String end) {
        JTextField startField = new JTextField(start, 6);
        JTextField endField = new JTextField(end, 6);
        int number = parts.size() + 1;
        startField.setName("tramo-inicio-" + number);
        endField.setName("tramo-fin-" + number);
        JPanel row = Ui.row(new JLabel("Tramo " + number), Ui.label("Inicio", startField), startField,
                Ui.label("Fin", endField), endField);
        parts.add(new PartFields(startField, endField, row));
        partRows.add(row);
    }

    private void removePart() {
        partRows.remove(parts.removeLast().row());
    }

    private void adjustParts() {
        Kind selected = (Kind) kind.getSelectedItem();
        guardRow.setVisible(selected == Kind.GUARD);
        if (selected == Kind.SPLIT) {
            if (parts.size() == 1) {
                if (parts.getFirst().end().getText().equals("16:00")) parts.getFirst().end().setText("14:00");
                addPart("17:00", "21:00");
            }
        } else {
            while (parts.size() > 1) removePart();
        }
        addPart.setVisible(selected == Kind.SPLIT && parts.size() < 8);
        removePart.setVisible(selected == Kind.SPLIT && parts.size() > 2);
        partRows.revalidate();
        partRows.repaint();
    }

    void showSchedules(List<Api.Schedule> data) {
        var rows = data.stream().map(schedule -> new Object[]{
                schedule.name(), Kind.valueOf(schedule.kind()), schedule.days().stream()
                .map(day -> shortDay(DayOfWeek.valueOf(day))).collect(Collectors.joining(" ")),
                schedule.parts().stream().map(part -> part.start() + "–" + part.end()).collect(Collectors.joining(" y ")),
                schedule.post()}).toList();

        Ui.rows(schedules, COLUMNS, rows);
    }

    private String shortDay(DayOfWeek day) {
        return switch (day) {
            case MONDAY -> "Lu";
            case TUESDAY -> "Ma";
            case WEDNESDAY -> "Mi";
            case THURSDAY -> "Ju";
            case FRIDAY -> "Vi";
            case SATURDAY -> "Sá";
            case SUNDAY -> "Do";
        };
    }

    private enum Kind {
        CONTINUOUS("Corrido"), SPLIT("Partido"), SHIFT("Turno"), GUARD("Guardia");

        private final String label;
        Kind(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }

    private record PartFields(JTextField start, JTextField end, JPanel row) {}
}
