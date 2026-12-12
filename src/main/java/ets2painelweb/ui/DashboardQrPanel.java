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
    private final JTextField address = readOnlyField();
    private final JLabel adapter = new JLabel(" ");
    private final JLabel hint = new JLabel();
    private final JLabel preview = new JLabel();
    private final JButton enlarge = button(tr("QR-код", "QR code"), () -> showLargeCode(this, address.getText()));

    DashboardQrPanel(Runnable open, Runnable copy) {
        super(new BorderLayout(14, 0));
        setOpaque(false);
        preview.setPreferredSize(new Dimension(144, 144));
        add(preview, BorderLayout.EAST);

        JPanel details = new JPanel(new BorderLayout(0, 6));
        details.setOpaque(false);
        JPanel network = new JPanel(new BorderLayout(0, 4));
        network.setOpaque(false);
        network.add(address, BorderLayout.NORTH);
        adapter.setPreferredSize(new Dimension(1, adapter.getPreferredSize().height));
        network.add(adapter, BorderLayout.CENTER);
        details.add(network, BorderLayout.NORTH);
        details.add(hint, BorderLayout.CENTER);
        details.add(actions(primaryButton(tr("Открыть панель", "Open dashboard"), open),
                button(tr("Копировать", "Copy"), copy), enlarge), BorderLayout.SOUTH);
        add(details, BorderLayout.CENTER);
    }

    void updateAddress(Ipv4NetworkInterface network, String url) {
        address.setText(url);
        adapter.setText(network.toString());
        adapter.setToolTipText(network.toString());
        boolean localOnly = network.localOnly();
        ImageIcon icon = localOnly ? null : code(url, 144);
        preview.setIcon(icon);
        preview.setVisible(icon != null);
        enlarge.setVisible(icon != null);
        hint.setForeground(icon == null ? warningColor() : UIManager.getColor("Label.foreground"));
        if (localOnly) {
            hint.setText(tr("<html>Адрес доступен только на этом ПК.<br>Выберите адаптер в разделе «Сеть».</html>",
                    "<html>This address only works on this PC.<br>Select an adapter under Network.</html>"));
        } else if (icon == null) {
            hint.setText(tr("QR-код недоступен. Откройте адрес вручную.",
                    "QR code unavailable. Open the address manually."));
        } else {
            hint.setText(tr("<html>Подключите телефон к той же сети, что и ПК.<br>Отсканируйте QR-код камерой телефона.</html>",
                    "<html>Connect your phone to the same network as this PC.<br>Scan the QR code with your phone camera.</html>"));
        }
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
