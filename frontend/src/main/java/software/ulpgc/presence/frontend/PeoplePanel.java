package software.ulpgc.presence.frontend;

import software.ulpgc.presence.contract.Api;

import javax.swing.*;
import java.util.List;

final class PeoplePanel extends JPanel {
    private static final String[] COLUMNS = {"Persona"};
    private final JTable people = Ui.table();

    PeoplePanel(PresenceClient client, JLabel message, Runnable refresh) {
        people.setName("personas-tabla");
        Ui.rows(people, COLUMNS, List.of());

        JTextField nameField = new JTextField(24);
        nameField.setName("persona-nombre");
        JButton save = new JButton("Guardar persona");
        save.addActionListener(event -> {
            String name = nameField.getText().strip();
            Ui.save(save, message, () -> client.createPerson(name), "Persona guardada.", refresh);
        });

        Ui.formAndTable(this, Ui.row(Ui.label("Nombre", nameField), nameField, save), people);
    }

    void showPeople(List<Api.Person> data) {
        var rows = data.stream().map(person -> new Object[]{person.name()}).toList();
        Ui.rows(people, COLUMNS, rows);
    }
}
