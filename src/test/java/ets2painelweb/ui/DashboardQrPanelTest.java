package ets2painelweb.ui;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import ets2painelweb.Language;
import ets2painelweb.web.WebServer.Connections;
import org.junit.jupiter.api.Test;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

import static org.junit.jupiter.api.Assertions.*;

class DashboardQrPanelTest {
    @Test void bothSizesEncodeTheExactUrl() throws Exception {
        String url = "http://192.168.123.234:65535/";
        for (int size : new int[]{80, 300}) {
            ImageIcon icon = DashboardQrPanel.code(url, size);
            assertEquals(size, icon.getIconWidth());
            assertEquals(size, icon.getIconHeight());
            assertEquals(url, decode(icon));
        }
    }

    @Test void switchingAdaptersReplacesTheCodeAndDisablesItForLoopback() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            String language = Language.tr("ru", "en");
            LookAndFeel original = UIManager.getLookAndFeel();
            try {
                for (String theme : new String[]{ThemeManager.DARK, ThemeManager.LIGHT}) {
                    assertTrue(ThemeManager.apply(theme));
                    for (String lang : new String[]{"ru", "en"}) {
                        Language.select(lang);
                        DashboardQrPanel panel = new DashboardQrPanel(() -> {}, () -> {});
                        JButton preview = panel.qrButton;
                        for (String ip : new String[]{"192.168.0.10", "10.0.0.3", "127.0.0.1", "192.168.0.11"}) {
                            String url = "http://" + ip + ":25560/";
                            panel.updateAddress(new Ipv4NetworkInterface(ip, "Ethernet", ip), url);
                            assertEquals(ip.equals("127.0.0.1"), panel.notice.isVisible());
                            panel.updateCounts(new Connections(2, 3));
                            assertTrue(panel.status.isVisible());
                            assertEquals(Language.tr("Устройства ≈ 2  ·  Сеансы 3", "Devices ≈ 2  ·  Sessions 3"),
                                    panel.status.getText());
                            panel.updateCounts(new Connections(0, 0));
                            assertEquals(preview.isEnabled(), panel.status.isVisible());
                            assertEquals(Language.tr("Ожидание подключения", "Waiting for a connection"),
                                    panel.status.getText());
                            if (ip.equals("127.0.0.1")) {
                                assertFalse(preview.isEnabled());
                                assertNull(panel.currentCode());
                            } else {
                                assertTrue(preview.isEnabled());
                                assertEquals(url, assertDoesNotThrow(() -> decode(panel.currentCode())));
                            }
                        }
                        panel.updateAddress(new Ipv4NetworkInterface("lan", "Ethernet", "10.0.0.3"), "");
                        assertFalse(preview.isEnabled());
                        assertFalse(panel.status.isVisible());
                        assertEquals(Language.tr("Сервер недоступен", "Server unavailable"), panel.notice.getText());
                    }
                }
            } finally {
                assertDoesNotThrow(() -> UIManager.setLookAndFeel(original));
                Language.select(language);
            }
        });
    }

    private static String decode(ImageIcon icon) throws Exception {
        BufferedImage image = (BufferedImage) icon.getImage();
        int size = image.getWidth();
        int[] pixels = image.getRGB(0, 0, size, size, null, 0, size);
        RGBLuminanceSource source = new RGBLuminanceSource(size, size, pixels);
        return new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(source))).getText();
    }
}
