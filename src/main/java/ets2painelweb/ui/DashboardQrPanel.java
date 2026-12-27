package ets2painelweb.ui;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

import static ets2painelweb.Language.tr;
import static ets2painelweb.ui.WindowComponents.*;

final class DashboardQrPanel extends JPanel {
    private final JButton address;
    private final JLabel adapter = label(" ", 14, false);
    final JButton qrButton;
    private ImageIcon currentCode;

    ImageIcon currentCode() { return currentCode; }

    private final JLabel devices = label("", 13, true);
    private final JLabel sessions = label("", 13, false);

    void updateCounts(ets2painelweb.web.WebServer.Connections counts) {
        devices.setText(tr("Устройства ≈ ", "Devices ≈ ") + counts.devices());
        sessions.setText(tr("Сеансы · ", "Sessions · ") + counts.sessions());
    }

    DashboardQrPanel(Runnable open, Runnable copy) {
        super(new BorderLayout(16, 0));
        setOpaque(false);
        JPanel details = new JPanel(new BorderLayout(0, 5));
        address = button(" ", open);
        address.setFont(address.getFont().deriveFont(Font.BOLD, 15f));
        address.setIcon(DashboardIcon.OPEN);
        address.setHorizontalTextPosition(SwingConstants.LEFT);
        address.setHorizontalAlignment(SwingConstants.LEFT);
        address.setBackground(UIManager.getColor("Panel.background"));
        address.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        address.setPreferredSize(new Dimension(1, 34));
        details.add(address, BorderLayout.NORTH);
        adapter.setFont(adapter.getFont().deriveFont(12f));
        adapter.putClientProperty("html.disable", true);
        adapter.setPreferredSize(new Dimension(1, 18));
        details.add(adapter);
        JButton launch = primaryButton(tr("Открыть панель", "Open dashboard"), open);
        launch.setIcon(DashboardIcon.OPEN);
        JButton duplicate = button(tr("Копировать", "Copy"), copy);
        duplicate.setIcon(DashboardIcon.COPY);
        qrButton = button(tr("QR-код", "QR code"), () -> JOptionPane.showMessageDialog(this,
                new Object[]{currentCode, address.getText()}, tr("QR-код панели", "Dashboard QR code"),
                JOptionPane.PLAIN_MESSAGE));
        qrButton.setEnabled(false);
        JPanel buttons = actions(launch, duplicate, qrButton);
        ((FlowLayout) buttons.getLayout()).setHgap(4);
        details.add(buttons, BorderLayout.SOUTH);
        add(details);

        JPanel stats = new JPanel(new GridLayout(3, 1));
        stats.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 1, 0, 0, borderColor()),
                BorderFactory.createEmptyBorder(0, 16, 0, 10)));
        JLabel heading = label(tr("ПОДКЛЮЧЕНО", "CONNECTED"), 11, true);
        heading.setForeground(mutedColor());
        stats.add(heading);
        stats.add(devices);
        stats.add(sessions);
        sessions.setIcon(DashboardIcon.DOT);
        sessions.setForeground(successColor());
        updateCounts(new ets2painelweb.web.WebServer.Connections(0, 0));
        add(stats, BorderLayout.EAST);
    }

    void updateAddress(Ipv4NetworkInterface network, String url) {
        address.setText(url);
        currentCode = url.isEmpty() || network.localOnly() ? null : code(url, 300);
        qrButton.setEnabled(currentCode != null);
        adapter.setForeground(currentCode == null ? warningColor() : mutedColor());
        adapter.setText(network.localOnly() ? tr("Только этот ПК. Выберите адаптер в разделе «Сеть».",
                "This PC only. Select an adapter under Network.")
                : currentCode == null ? tr("QR-код недоступен. Откройте адрес вручную.", "QR code unavailable. Open the address manually.")
                : network.name() + tr(" · Локальная сеть", " · Local network"));
        adapter.setToolTipText(adapter.getText());
    }

    static void showLargeCode(Component parent, String url) {
        JOptionPane.showMessageDialog(parent, new Object[]{code(url, 300), url},
                tr("QR-код панели", "Dashboard QR code"), JOptionPane.PLAIN_MESSAGE);
    }

    static ImageIcon code(String url, int size) {
        try {
            BitMatrix matrix = new QRCodeWriter().encode(url, BarcodeFormat.QR_CODE, size, size);
            BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_BYTE_BINARY);
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    image.setRGB(x, y, matrix.get(x, y) ? Color.BLACK.getRGB() : Color.WHITE.getRGB());
                }
            }
            return new ImageIcon(image, url);
        } catch (WriterException e) {
            return null;
        }
    }
}
