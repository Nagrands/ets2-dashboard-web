package ets2painelweb.ui;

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

/** Direct links to the modern panels using the same skin IDs as the web menu. */
final class DashboardCatalog {
    private record Entry(String id, JTextArea address, JButton qr) {}

    final JPanel page = WindowComponents.page(tr("Панели", "Panels"),
            tr("Откройте панель на ПК или отсканируйте её QR-код телефоном.",
                    "Open a dashboard on this PC or scan its QR code with your phone."));
    private final List<Entry> entries = new ArrayList<>();
    private final Path skins;
    private final Consumer<String> open;
    private final Consumer<String> copy;

    DashboardCatalog(Path html, Consumer<String> open, Consumer<String> copy) {
        this.skins = html.resolve("skins");
        this.open = open;
        this.copy = copy;
        addPanel("digital", tr("Цифровая", "Digital"), tr("Скорость и запас топлива", "Speed and fuel level"));
        addPanel("gauges", tr("Со шкалами", "Twin gauges"), tr("Спидометр и тахометр", "Speedometer and tachometer"));
        addPanel("controls", tr("С кнопками", "Touch controls"), tr("Крупные сенсорные кнопки", "Large touch controls"));
    }

    private void addPanel(String id, String title, String description) {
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
        details.add(actions(primaryButton(tr("Открыть", "Open"), () -> open.accept(address.getText())),
                button(tr("Копировать", "Copy"), () -> copy.accept(address.getText())), qr), BorderLayout.SOUTH);
        row.add(details, BorderLayout.CENTER);
        addSection(page, card(title, row));
        entries.add(new Entry(id, address, qr));
    }

    void updateAddress(Ipv4NetworkInterface network, String baseUrl) {
        for (Entry entry : entries) {
            String url = baseUrl + "dashboard-host.html?skin=" + entry.id();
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
