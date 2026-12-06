package software.ulpgc.presence.frontend;

import software.ulpgc.presence.contract.Api;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

final class Ui {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/uuuu");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm");

    record Choice(long id, String label) {
        @Override public String toString() { return label; }
    }

    private Ui() {}

    static JPanel row(JComponent... components) {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        for (JComponent component : components) panel.add(component);
        return panel;
    }

    static JPanel column(JPanel... rows) {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        for (JPanel row : rows) panel.add(row);
        return panel;
    }

    static void formAndTable(JPanel panel, JPanel form, JTable table) {
        panel.setLayout(new BorderLayout(0, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 4, 4, 4));
        panel.add(form, BorderLayout.NORTH);
        panel.add(new JScrollPane(table), BorderLayout.CENTER);
    }

    static JLabel label(String text, JComponent view) {
        JLabel label = new JLabel(text);
        label.setLabelFor(view);
        return label;
    }

    static JLabel heading(String text) {
        JLabel title = new JLabel(text);
        title.setFont(title.getFont().deriveFont(java.awt.Font.BOLD, 21f));
        return title;
    }

    static void message(JLabel label, String text, boolean error) {
        label.setForeground(error ? new Color(155, 35, 48) : new Color(31, 95, 46));
        label.setText(text.isBlank() ? " " : text);
    }

    static JTable table() {
        JTable table = new JTable();
        table.setRowHeight(26);
        table.setFillsViewportHeight(true);
        return table;
    }

    static void rows(JTable table, String[] titles, List<Object[]> rows) {
        table.setModel(new DefaultTableModel(rows.toArray(Object[][]::new), titles) {
            @Override
            public boolean isCellEditable(int row, int column) { return false; }
        });
        table.getTableHeader().setReorderingAllowed(false);
    }

    static List<Choice> people(List<Api.Person> people) {
        return people.stream().map(person -> new Choice(person.id(), person.name())).toList();
    }

    static void choices(JComboBox<Choice> combo, List<Choice> choices, String placeholder) {
        Choice selected = (Choice) combo.getSelectedItem();
        var model = new DefaultComboBoxModel<Choice>();
        if (placeholder != null) model.addElement(new Choice(0, placeholder));
        for (Choice choice : choices) model.addElement(choice);
        combo.setModel(model);
        if (selected == null) return;
        choices.stream().filter(choice -> choice.id() == selected.id()).findFirst().ifPresent(combo::setSelectedItem);
    }

    static String choiceLabel(List<Choice> choices, long id) {
        return choices.stream().filter(choice -> choice.id() == id).map(Choice::label).findFirst().orElse("—");
    }

    static long selectedId(JComboBox<Choice> combo) {
        Choice selected = (Choice) combo.getSelectedItem();
        return selected == null ? 0 : selected.id();
    }

    static long requiredId(JComboBox<Choice> combo, String message) {
        long id = selectedId(combo);
        if (id == 0) throw new IllegalArgumentException(message);
        return id;
    }

    static LocalDate readDate(JTextField field) {
        try {
            return LocalDate.parse(field.getText().strip());
        } catch (DateTimeParseException failure) {
            throw new IllegalArgumentException("Escribe las fechas en formato AAAA-MM-DD.");
        }
    }

    static String date(String date) {
        return LocalDate.parse(date).format(DATE);
    }

    static String time(String at, ZoneId zone) {
        return TIME.withZone(zone).format(Instant.parse(at));
    }

    static String dateTime(String at, ZoneId zone) {
        return DATE_TIME.withZone(zone).format(Instant.parse(at));
    }

    static String minutes(long total) {
        long hours = total / 60;
        long remaining = total % 60;
        if (hours == 0) return remaining + " min";
        return hours + " h" + (remaining == 0 ? "" : " " + remaining + " min");
    }

    static void save(JButton button, JLabel status, Callable<?> operation, String confirmation, Runnable refresh) {
        button.setEnabled(false);
        message(status, "", false);
        run(operation, result -> {
            message(status, confirmation, false);
            refresh.run();
        }, error -> message(status, error, true), () -> button.setEnabled(true));
    }

    static <T> void run(Callable<T> work, Consumer<T> success, Consumer<String> failure, Runnable finished) {
        new SwingWorker<T, Void>() {
            @Override protected T doInBackground() throws Exception { return work.call(); }

            @Override protected void done() {
                try {
                    success.accept(get());
                } catch (ExecutionException exception) {
                    Throwable cause = exception.getCause();
                    failure.accept(cause.getMessage() == null ? "No se pudo completar la operación." : cause.getMessage());
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    failure.accept("Se interrumpió la consulta.");
                } finally {
                    finished.run();
                }
            }
        }.execute();
    }

    static <T> void run(Callable<T> work, Consumer<T> success, Consumer<String> failure) {
        run(work, success, failure, () -> {});
    }
}
