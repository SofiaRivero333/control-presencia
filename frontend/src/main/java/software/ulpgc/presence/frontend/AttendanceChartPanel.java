package software.ulpgc.presence.frontend;

import software.ulpgc.presence.contract.Api;

import javax.swing.*;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Point;
import java.awt.RenderingHints;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

final class AttendanceChartPanel extends JPanel {
    private static final Color EXPECTED = new Color(0x6456B8);
    private static final Color WORKED = new Color(0x087F8C);
    private static final Color TRACK = new Color(0xE1E6EE);

    private final JPanel rows = new JPanel(new GridLayout(0, 1, 0, 8));
    private final JScrollPane scroll;

    AttendanceChartPanel() {
        super(new BorderLayout(0, 4));
        JPanel entries = new JPanel(new BorderLayout());
        entries.setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
        entries.add(rows, BorderLayout.NORTH);
        scroll = new JScrollPane(entries);
        scroll.getVerticalScrollBar().setUnitIncrement(32);
        add(Ui.row(legend("Horas previstas", EXPECTED), legend("Horas trabajadas", WORKED)), BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);
    }

    void showDays(List<Api.Daily> records) {
        showRows(records.stream().sorted(Comparator.comparing(Api.Daily::date))
                .map(day -> new Hours(Ui.date(day.date()), day.expectedMinutes(), day.workedMinutes()))
                .toList());
    }

    void showPeople(List<Api.Daily> records) {
        var byPerson = records.stream().collect(Collectors.groupingBy(Api.Daily::person));
        var nameCounts = byPerson.keySet().stream()
                .collect(Collectors.groupingBy(Api.Person::name, Collectors.counting()));
        List<Hours> totals = byPerson.entrySet().stream().map(entry -> {
            Api.Person person = entry.getKey();
            String label = nameCounts.get(person.name()) > 1
                    ? person.name() + " (#" + person.id() + ")" : person.name();
            long expected = entry.getValue().stream().mapToLong(Api.Daily::expectedMinutes).sum();
            long worked = entry.getValue().stream().mapToLong(Api.Daily::workedMinutes).sum();
            return new Hours(label, expected, worked);
        }).sorted(Comparator.comparingLong(Hours::worked).reversed().thenComparing(Hours::label)).toList();
        showRows(totals);
    }

    private void showRows(List<Hours> data) {
        long maximum = data.stream().mapToLong(hours -> Math.max(hours.expected(), hours.worked()))
                .max().orElse(0);
        long scale = Math.max(1, maximum);
        JLabel sampleLabel = new JLabel();
        var metrics = sampleLabel.getFontMetrics(sampleLabel.getFont());
        int labelWidth = Math.min(220, data.stream().mapToInt(hours -> metrics.stringWidth(hours.label()))
                .max().orElse(0) + 4);

        rows.removeAll();
        for (Hours hours : data) rows.add(hoursRow(hours, scale, labelWidth));
        rows.revalidate();
        rows.repaint();
        scroll.getViewport().setViewPosition(new Point());
    }

    private JPanel hoursRow(Hours hours, long scale, int labelWidth) {
        JPanel row = new JPanel(new BorderLayout(10, 0));
        JLabel label = new JLabel();
        label.putClientProperty("html.disable", true);
        label.setText(hours.label());
        Dimension size = label.getPreferredSize();
        if (size.width > labelWidth) label.setToolTipText("«" + hours.label() + "»");
        label.setPreferredSize(new Dimension(labelWidth, size.height));
        row.add(label, BorderLayout.WEST);
        JPanel bars = new JPanel(new GridLayout(2, 1, 0, 2));
        bars.add(barRow("Previsto", hours.expected(), scale, EXPECTED));
        bars.add(barRow("Trabajado", hours.worked(), scale, WORKED));
        row.add(bars, BorderLayout.CENTER);
        return row;
    }

    private JPanel barRow(String series, long minutes, long scale, Color color) {
        String duration = Ui.minutes(minutes);
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.add(new Bar((double) minutes / scale, color), BorderLayout.CENTER);
        JLabel label = new JLabel(duration, SwingConstants.RIGHT);
        label.setPreferredSize(new Dimension(88, label.getPreferredSize().height));
        label.getAccessibleContext().setAccessibleName(series + " " + duration);
        row.add(label, BorderLayout.EAST);
        row.setToolTipText(series + " · " + duration);
        return row;
    }

    private JPanel legend(String text, Color color) {
        JPanel item = new JPanel(new BorderLayout(6, 0));
        Bar swatch = new Bar(1, color);
        swatch.setPreferredSize(new Dimension(20, 16));
        item.add(swatch, BorderLayout.WEST);
        item.add(new JLabel(text), BorderLayout.CENTER);
        return item;
    }

    private record Hours(String label, long expected, long worked) {
    }

    private static final class Bar extends JComponent {
        private final double ratio;
        private final Color color;

        private Bar(double ratio, Color color) {
            this.ratio = ratio;
            this.color = color;
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int height = Math.min(12, getHeight());
            int top = (getHeight() - height) / 2;
            g.setColor(TRACK);
            g.fillRoundRect(0, top, getWidth(), height, 6, 6);
            if (ratio > 0) {
                int width = Math.max(1, (int) Math.round(getWidth() * ratio));
                g.setColor(color);
                g.fillRoundRect(0, top, width, height, 6, 6);
            }
            g.dispose();
        }
    }
}

