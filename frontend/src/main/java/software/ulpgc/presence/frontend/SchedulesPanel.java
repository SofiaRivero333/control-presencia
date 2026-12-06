package software.ulpgc.presence.frontend;

import software.ulpgc.presence.contract.Api;

import javax.swing.*;
import java.awt.BorderLayout;
import java.time.LocalDate;
import java.util.List;

final class SchedulesPanel extends JPanel {
    private final PresenceClient client;
    private final JLabel message = new JLabel(" ");
    private final ScheduleEditorPanel editor;
    private final AssignmentsPanel assignments;
    private final ExceptionsPanel exceptions;
    private final PeoplePanel people;
    private int catalogRequest;

    SchedulesPanel(PresenceClient client, LocalDate today) {
        this.client = client;
        editor = new ScheduleEditorPanel(client, message, this::loadCatalog);
        assignments = new AssignmentsPanel(client, today, message, this::loadCatalog);
        exceptions = new ExceptionsPanel(client, today, message, this::loadCatalog);
        people = new PeoplePanel(client, message, this::loadCatalog);

        JTabbedPane categories = new JTabbedPane();
        categories.addTab("Nuevo horario", editor);
        categories.addTab("Asignar horario", assignments);
        categories.addTab("Excepciones", exceptions);
        categories.addTab("Personas", people);

        setLayout(new BorderLayout(0, 8));
        setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
        message.setName("horarios-mensaje");
        add(Ui.row(Ui.heading("Horarios")), BorderLayout.NORTH);
        add(categories, BorderLayout.CENTER);
        add(message, BorderLayout.SOUTH);
    }

    void loadCatalog() {
        int request = ++catalogRequest;
        Ui.run(() -> new Catalog(client.people(), client.schedules(), client.assignments(), client.exceptions()), data -> {
            if (request == catalogRequest) showCatalog(data);
        }, error -> {
            if (request == catalogRequest) Ui.message(message, error, true);
        });
    }

    private void showCatalog(Catalog data) {
        List<Ui.Choice> personOptions = Ui.people(data.people());
        List<Ui.Choice> scheduleOptions = data.schedules().stream()
                .map(schedule -> new Ui.Choice(schedule.id(), schedule.name())).toList();

        editor.showSchedules(data.schedules());
        assignments.showAssignments(data.assignments(), personOptions, scheduleOptions);
        exceptions.showExceptions(data.exceptions(), personOptions, scheduleOptions);
        people.showPeople(data.people());
    }

    private record Catalog(List<Api.Person> people, List<Api.Schedule> schedules,
                           List<Api.Assignment> assignments, List<Api.Exception> exceptions) {}
}
