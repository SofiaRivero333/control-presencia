package software.ulpgc.presence.frontend;

import software.ulpgc.presence.contract.Api;

import javax.swing.*;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.time.ZoneId;

final class PunchPanel extends JPanel {
    private final PresenceClient client;
    private final ZoneId zone;
    private final JComboBox<Ui.Choice> people = new JComboBox<>();
    private final JButton in = new JButton("Entrada");
    private final JButton out = new JButton("Salida");
    private final JLabel current = new JLabel("Selecciona una persona.");
    private final JLabel message = new JLabel(" ");
    private boolean loadingPeople;
    private boolean registering;
    private int presenceRequest;

    PunchPanel(PresenceClient client, ZoneId zone) {
        this.client = client;
        this.zone = zone;
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));

        people.setName("fichar-persona");
        people.setPrototypeDisplayValue(new Ui.Choice(0, "Selecciona una persona    "));
        current.setName("fichar-estado");
        message.setName("fichar-mensaje");

        JLabel personLabel = new JLabel("Persona");
        personLabel.setLabelFor(people);
        JPanel controls = new JPanel(new GridLayout(0, 1, 0, 6));
        controls.add(Ui.row(Ui.heading("Fichar")));
        controls.add(Ui.row(personLabel, people));
        controls.add(Ui.row(in, out));
        controls.add(Ui.row(current));
        controls.add(Ui.row(message));
        add(controls, BorderLayout.NORTH);

        people.addActionListener(event -> {
            if (loadingPeople) return;
            Ui.message(message, "", false);
            refreshStatus();
        });
        in.addActionListener(event -> register("IN"));
        out.addActionListener(event -> register("OUT"));
        setControls();
    }

    void loadPeople() {
        if (loadingPeople || registering) return;
        loadingPeople = true;
        setControls();

        Ui.run(client::people, found -> {
            Ui.choices(people, Ui.people(found), found.isEmpty() ? "Sin personas" : null);
            refreshStatus();
        }, error -> Ui.message(message, error, true), () -> {
            loadingPeople = false;
            setControls();
        });
    }

    private void refreshStatus() {
        int request = ++presenceRequest;
        long personId = Ui.selectedId(people);
        if (personId == 0) {
            current.setText("Crea una persona y asigna un horario para empezar.");
            setControls();
            return;
        }
        setControls();
        Ui.run(() -> client.current(personId), presence -> {
            if (request != presenceRequest) return;
            current.setText(status(presence));
        }, error -> {
            if (request == presenceRequest) Ui.message(message, error, true);
        });
    }

    private String status(Api.Current presence) {
        if (!presence.present()) return "Fuera.";
        return "Dentro desde las " + Ui.time(presence.punches().getLast().at(), zone) + ".";
    }

    private void register(String type) {
        long personId = Ui.selectedId(people);
        if (personId == 0 || registering) return;

        registering = true;
        presenceRequest++;
        setControls();
        Ui.message(message, "", false);

        Ui.run(() -> client.punch(personId, type), punch -> {
            boolean entry = punch.type().equals("IN");
            String time = Ui.time(punch.at(), zone);
            current.setText(entry ? "Dentro desde las " + time + "." : "Fuera.");
            Ui.message(message, (entry ? "Entrada" : "Salida") + " registrada a las " + time + ".", false);
        }, error -> Ui.message(message, error, true), () -> {
            registering = false;
            setControls();
        });
    }

    private void setControls() {
        boolean ready = !registering && !loadingPeople;
        people.setEnabled(ready);
        in.setEnabled(ready && Ui.selectedId(people) != 0);
        out.setEnabled(ready && Ui.selectedId(people) != 0);
    }
}
