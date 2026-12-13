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
    private final JButton preview = button("", () -> showLargeCode(this, url()));
    private static final int SIZE = 80;

    DashboardQrPanel(Runnable open, Runnable copy) {
        super(new BorderLayout(12, 8));
        setOpaque(false);
        String qr = tr("Увеличить QR-код", "Enlarge QR code");
        preview.setToolTipText(qr);
        preview.getAccessibleContext().setAccessibleName(qr);
        preview.setPreferredSize(new Dimension(SIZE, SIZE));
        preview.setBorder(BorderFactory.createEmptyBorder());
        preview.setContentAreaFilled(false);
        add(preview, BorderLayout.EAST);

        JPanel details = new JPanel(new GridLayout(3, 1));
        details.setOpaque(false);
        JLabel caption = label(tr("Адрес приборной панели", "Dashboard address"), 14, false);
        caption.setForeground(mutedColor());
        details.add(caption);
        address = button(" ", open);
        address.setFont(caption.getFont().deriveFont(15f));
        address.setIcon(DashboardIcon.OPEN);
        address.setHorizontalTextPosition(SwingConstants.LEFT);
        address.setHorizontalAlignment(SwingConstants.LEFT);
        address.setContentAreaFilled(false);
        address.setForeground(UIManager.getColor("Label.foreground"));
        address.setBorder(BorderFactory.createEmptyBorder());
        address.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        details.add(address);
        adapter.putClientProperty("html.disable", true);
        adapter.setPreferredSize(new Dimension(1, adapter.getPreferredSize().height));
        details.add(adapter);
        add(details, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new BorderLayout(8, 0));
        buttons.setOpaque(false);
        JButton launch = primaryButton(tr("Открыть панель", "Open dashboard"), open);
        launch.setIcon(DashboardIcon.OPEN);
        launch.putClientProperty("JButton.buttonType", null);
        launch.setFont(launch.getFont().deriveFont(Font.PLAIN, 15f));
        launch.setPreferredSize(new Dimension(190, 38));
        buttons.add(launch, BorderLayout.CENTER);
        JButton duplicate = button("", copy);
        duplicate.setIcon(DashboardIcon.COPY);
        duplicate.setPreferredSize(new Dimension(40, 38));
        duplicate.setToolTipText(tr("Копировать адрес", "Copy address"));
        duplicate.getAccessibleContext().setAccessibleName(duplicate.getToolTipText());
        buttons.add(duplicate, BorderLayout.EAST);
        add(buttons, BorderLayout.SOUTH);
    }

    private String url() { return address.getText(); }

    void updateAddress(Ipv4NetworkInterface network, String url) {
        address.setText(url);
        ImageIcon icon = network.localOnly() ? null : code(url, SIZE);
        preview.setIcon(icon);
        preview.setVisible(icon != null);
        adapter.setForeground(icon == null ? warningColor() : mutedColor());
        adapter.setText(network.localOnly() ? tr("Только этот ПК. Выберите адаптер в разделе «Сеть».",
                "This PC only. Select an adapter under Network.")
                : icon == null ? tr("QR-код недоступен. Откройте адрес вручную.", "QR code unavailable. Open the address manually.")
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
