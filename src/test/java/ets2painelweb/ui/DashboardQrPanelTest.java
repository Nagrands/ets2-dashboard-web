package ets2painelweb.ui;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import ets2painelweb.Language;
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

    @Test void switchingAdaptersReplacesTheCodeAndHidesItForLoopback() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            String language = Language.tr("ru", "en");
            LookAndFeel original = UIManager.getLookAndFeel();
            try {
                for (String theme : new String[]{ThemeManager.DARK, ThemeManager.LIGHT}) {
                    assertTrue(ThemeManager.apply(theme));
                    for (String lang : new String[]{"ru", "en"}) {
                        Language.select(lang);
                        DashboardQrPanel panel = new DashboardQrPanel(() -> {}, () -> {});
                        JButton preview = (JButton) ((BorderLayout) panel.getLayout()).getLayoutComponent(BorderLayout.EAST);
                        for (String ip : new String[]{"192.168.0.10", "10.0.0.3", "127.0.0.1", "192.168.0.11"}) {
                            String url = "http://" + ip + ":25560/";
                            panel.updateAddress(new Ipv4NetworkInterface(ip, "Ethernet", ip), url);
                            if (ip.equals("127.0.0.1")) {
                                assertFalse(preview.isVisible());
                                assertNull(preview.getIcon());
                            } else {
                                assertTrue(preview.isVisible());
                                assertEquals(url, assertDoesNotThrow(() -> decode((ImageIcon) preview.getIcon())));
                            }
                        }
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
