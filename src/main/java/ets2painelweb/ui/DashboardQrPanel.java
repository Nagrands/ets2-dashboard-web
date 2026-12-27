package ets2painelweb.ui;

import ets2painelweb.web.WebServer.Connections;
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
    private final JButton copyButton;
    final JButton qrButton;
    final JLabel status = label(" ", 13, false);
    final JLabel notice = label(" ", 13, false);
    private ImageIcon currentCode;
    private Connections counts = new Connections(0, 0);

    ImageIcon currentCode() { return currentCode; }

    void updateCounts(Connections next) {
        if (counts.equals(next)) return;
        counts = next;
        refreshStatus();
    }

    private void refreshStatus() {
        boolean connected = counts.sessions() > 0;
        status.setVisible(address.isEnabled() && (connected || !notice.isVisible()));
        status.setForeground(connected ? successColor() : mutedColor());
        status.setText(connected
                ? tr("Устройства ≈ ", "Devices ≈ ") + counts.devices()
                    + tr("  ·  Сеансы ", "  ·  Sessions ") + counts.sessions()
                : tr("Ожидание подключения", "Waiting for a connection"));
    }

    DashboardQrPanel(Runnable open, Runnable copy) {
        super(new BorderLayout(0, 6));
        setOpaque(false);
        address = button("", open);
        address.setFont(ThemeManager.font(true, 16));
        address.setHorizontalAlignment(SwingConstants.LEFT);
        address.setMargin(new Insets(0, 0, 0, 0));
        address.setPreferredSize(new Dimension(1, 36));
        copyButton = button(tr("Копировать", "Copy"), copy);
        copyButton.setToolTipText(copyButton.getText());
        copyButton.getAccessibleContext().setAccessibleName(copyButton.getText());
        copyButton.setText("");
        qrButton = button(tr("QR-код", "QR code"), () -> JOptionPane.showMessageDialog(this,
                new Object[]{currentCode, address.getText()}, tr("QR-код панели", "Dashboard QR code"),
                JOptionPane.PLAIN_MESSAGE));
        JPanel row = new JPanel(new BorderLayout(4, 0));
        row.add(address);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.TRAILING, 2, 2));
        actions.add(copyButton);
        actions.add(qrButton);
        row.add(actions, BorderLayout.EAST);
        add(row, BorderLayout.NORTH);
        notice.setIcon(DashboardIcon.DOT);
        status.setIcon(DashboardIcon.DOT);
        JPanel messages = new JPanel(new BorderLayout(0, 4));
        messages.add(notice, BorderLayout.NORTH);
        messages.add(status, BorderLayout.SOUTH);
        add(messages, BorderLayout.SOUTH);
        address.setEnabled(false);
        copyButton.setEnabled(false);
        qrButton.setEnabled(false);
    }

    void updateAddress(Ipv4NetworkInterface network, String url) {
        boolean available = !url.isEmpty();
        address.setEnabled(available);
        copyButton.setEnabled(available);
        address.setText(available ? url : "—");
        address.setToolTipText(available ? tr("Открыть в браузере · ", "Open in browser · ") + url : null);
        currentCode = !available || network.localOnly() ? null : code(url, 300);
        qrButton.setEnabled(currentCode != null);
        notice.setVisible(currentCode == null);
        notice.setForeground(available ? warningColor() : new Color(ThemeManager.isDark() ? 0xff9797 : 0xb52235));
        notice.setText(!available ? tr("Сервер недоступен", "Server unavailable")
                : network.localOnly() ? tr("Только этот ПК. Выберите адаптер в разделе «Сеть».",
                        "This PC only. Select an adapter under Network.")
                : tr("QR-код недоступен. Откройте адрес вручную.", "QR code unavailable. Open the address manually."));
        refreshStatus();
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
