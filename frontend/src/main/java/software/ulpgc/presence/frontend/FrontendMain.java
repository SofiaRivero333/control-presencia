package software.ulpgc.presence.frontend;

import software.ulpgc.presence.contract.Api;

import javax.swing.*;
import java.awt.Dimension;
import java.time.LocalDate;
import java.time.ZoneId;

public final class FrontendMain {
    private FrontendMain() {}

    public static void main(String[] args) {
        String server = System.getenv("PRESENCE_API_URL");
        if (server == null || server.isBlank()) server = "http://127.0.0.1:7070";
        PresenceClient client = new PresenceClient(server);
        SwingUtilities.invokeLater(() -> open(client));
    }

    private static void open(PresenceClient client) {
        JFrame window = new JFrame("Control de presencia");
        window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        window.setMinimumSize(new Dimension(790, 520));
        window.setSize(1050, 660);
        window.setLocationRelativeTo(null);
        window.setVisible(true);
        connect(window, client);
    }

    private static void connect(JFrame window, PresenceClient client) {
        JLabel message = new JLabel("Conectando con el backend…");
        JButton retry = new JButton("Reintentar");
        retry.setVisible(false);
        retry.addActionListener(event -> connect(window, client));
        window.setContentPane(Ui.row(message, retry));
        window.validate();

        Ui.run(client::config, config -> {
            window.setContentPane(tabs(client, config));
            window.validate();
        }, error -> {
            Ui.message(message, error, true);
            retry.setVisible(true);
        });
    }

    static JTabbedPane tabs(PresenceClient client, Api.Config config) {
        ZoneId zone = ZoneId.of(config.zone());
        LocalDate today = LocalDate.parse(config.date());
        PunchPanel punches = new PunchPanel(client, zone);
        ReportsPanel reports = new ReportsPanel(client, zone, today);
        SchedulesPanel schedules = new SchedulesPanel(client, today);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Fichar", punches);
        tabs.addTab("Consultas", reports);
        tabs.addTab("Horarios", schedules);
        tabs.addChangeListener(event -> {
            switch (tabs.getSelectedIndex()) {
                case 0 -> punches.loadPeople();
                case 1 -> reports.loadPeople();
                case 2 -> schedules.loadCatalog();
            }
        });
        punches.loadPeople();
        return tabs;
    }
}
