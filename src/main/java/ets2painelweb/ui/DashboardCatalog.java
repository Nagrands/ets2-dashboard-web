package ets2painelweb.ui;

import ets2painelweb.catalog.*;
import ets2painelweb.config.PersistedSettings;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static ets2painelweb.Language.tr;
import static ets2painelweb.ui.WindowComponents.*;

/** Direct links to all panels using the same skin IDs as the web menu. */
final class DashboardCatalog {
    private record Entry(String id, JTextArea address, JButton qr, String group, JPanel card) {}

    final JPanel page = WindowComponents.page(tr("Панели", "Panels"),
            tr("Откройте панель на ПК или отсканируйте её QR-код телефоном.",
                    "Open a dashboard on this PC or scan its QR code with your phone."));
    private final List<Entry> entries = new ArrayList<>();
    private final Path skins;
    private final Consumer<String> open;
    private final Consumer<String> copy;

    private final PersistedSettings settings;
    private final JComboBox<String> filters = new JComboBox<>();
    private final List<String> groups = new ArrayList<>();

    DashboardCatalog(Path html, PersistedSettings settings, Consumer<String> open, Consumer<String> copy) {
        this.skins = html.resolve("skins");
        this.settings = settings;
        this.open = open;
        this.copy = copy;
        var panels = PanelCatalog.read(html);
        addFilter("all", tr("Все", "All"));
        for (String group : List.of("modern", "classic", "custom")) {
            if (panels.stream().anyMatch(p -> p.category().equals(group))) addFilter(group, caption(group));
        }
        addFilter("favorites", tr("Избранное", "Favorites"));
        filters.addActionListener(event -> filter());
        addSection(page, filters);
        for (var panel : panels) addPanel(panel);
        page.add(empty);
        filter();
    }

    private final JLabel empty = new JLabel(tr("Нет панелей в этой категории", "No dashboards in this category"));

    private static String caption(String group) {
        return switch (group) {
            case "modern" -> tr("Современные", "Modern");
            case "classic" -> tr("Классические", "Classic");
            default -> tr("Пользовательские", "Custom");
        };
    }

    private void addFilter(String id, String label) {
        groups.add(id);
        filters.addItem(label);
    }

    private void filter() {
        String group = groups.get(filters.getSelectedIndex());
        boolean found = false;
        for (var entry : entries) {
            boolean visible = group.equals("all") || group.equals(entry.group())
                    || (group.equals("favorites") && settings.favorites.contains(entry.id()));
            entry.card().setVisible(visible);
            found |= visible;
        }
        empty.setVisible(!found);
        page.revalidate();
        page.repaint();
    }

    private void toggle(String id, JButton star) {
        if (!settings.update(draft -> {
            if (!draft.favorites.remove(id)) draft.favorites.add(id);
        })) {
            JOptionPane.showMessageDialog(page, tr("Не удалось сохранить избранное.", "Could not save favorites."),
                    tr("Избранное", "Favorites"), JOptionPane.WARNING_MESSAGE);
            return;
        }
        star.setText(settings.favorites.contains(id) ? "★" : "☆");
        filter();
    }

    private void addPanel(PanelDefinition panel) {
        String id = panel.id();
        String language = tr("ru", "en");
        String title = panel.title(language);
        String description = caption(panel.category()) + " · " + panel.description(language);
        if (title.startsWith("<")) title = " " + title;
        JPanel row = new JPanel(new BorderLayout(14, 0));
        row.setOpaque(false);
        row.add(preview(id, title), BorderLayout.WEST);
        JPanel details = new JPanel(new BorderLayout(0, 6));
        details.setOpaque(false);
        details.add(new JLabel(description), BorderLayout.NORTH);
        JTextArea address = new JTextArea(2, 18);
        address.setFont(UIManager.getFont("Label.font"));
        address.setEditable(false);
        address.setOpaque(false);
        address.setLineWrap(true);
        address.setWrapStyleWord(true);
        details.add(address, BorderLayout.CENTER);
        JButton qr = button(tr("QR-код", "QR code"), () -> DashboardQrPanel.showLargeCode(page, address.getText()));
        JButton star = new JButton(settings.favorites.contains(id) ? "★" : "☆");
        star.setToolTipText(tr("Избранное", "Favorites"));
        star.addActionListener(event -> toggle(id, star));
        details.add(actions(primaryButton(tr("Открыть", "Open"), () -> open.accept(address.getText())),
                button(tr("Копировать", "Copy"), () -> copy.accept(address.getText())), qr, star), BorderLayout.SOUTH);
        row.add(details, BorderLayout.CENTER);
        JPanel tile = new JPanel(new BorderLayout());
        tile.setOpaque(false);
        tile.add(card(title, row));
        tile.setBorder(BorderFactory.createEmptyBorder(0, 0, 12, 0));
        tile.setAlignmentX(Component.LEFT_ALIGNMENT);
        page.add(tile);
        entries.add(new Entry(id, address, qr, panel.category(), tile));
    }

    void updateAddress(Ipv4NetworkInterface network, String baseUrl) {
        for (Entry entry : entries) {
            String url = baseUrl + "dashboard-host.html?skin=" + URLEncoder.encode(entry.id(), StandardCharsets.UTF_8);
            entry.address().setText(url);
            entry.address().setCaretPosition(0);
            entry.address().setToolTipText(url);
            entry.qr().setEnabled(!network.localOnly());
            entry.qr().setToolTipText(network.localOnly()
                    ? tr("Выберите адаптер в разделе «Сеть».", "Select an adapter under Network.") : null);
        }
    }

    private JLabel preview(String id, String title) {
        JLabel label = new JLabel(tr("Нет превью", "No preview"), SwingConstants.CENTER);
        label.setPreferredSize(new Dimension(174, 90));
        Path file = skins.resolve(id).resolve(tr("dashboard.jpg", "dashboard.en.jpg"));
        if (!java.nio.file.Files.isRegularFile(file)) file = skins.resolve(id).resolve("dashboard.jpg");
        try {
            BufferedImage image = ImageIO.read(file.toFile());
            if (image != null) {
                label.setText(null);
                label.setIcon(new ImageIcon(image.getScaledInstance(174, 90, Image.SCALE_SMOOTH), title));
            }
        } catch (IOException ignored) {
            // A missing preview must not prevent opening the dashboard.
        }
        return label;
    }
}
