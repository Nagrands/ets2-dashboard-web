package ets2painelweb.ui;

import org.junit.jupiter.api.Test;

import javax.swing.*;

import static org.junit.jupiter.api.Assertions.*;

class ThemeManagerTest {
    @Test void lucideIconsFollowForegroundAtDifferentScales() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JLabel host = new JLabel();
            for (double scale : new double[]{1, 1.25, 1.5}) {
                int size = (int)(16 * scale);
                for (DashboardIcon icon : DashboardIcon.values()) {
                    for (var color : new java.awt.Color[]{java.awt.Color.CYAN, java.awt.Color.RED}) {
                        host.setForeground(color);
                        var image = new java.awt.image.BufferedImage(size, size, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                        var g = image.createGraphics();
                        g.scale(scale, scale);
                        icon.paintIcon(host, g, 0, 0);
                        g.dispose();
                        assertTrue(java.util.Arrays.stream(image.getRGB(0, 0, size, size, null, 0, size))
                                .anyMatch(pixel -> (pixel >>> 24) > 100 && (pixel | 0xff000000) == color.getRGB()), icon.name());
                    }
                }
            }
        });
    }

    @Test void titleButtonsHighlightOnlyInsideRoundedBounds() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JButton button = new JButton();
            for (DashboardIcon icon : new DashboardIcon[]{DashboardIcon.MINIMIZE, DashboardIcon.MAXIMIZE,
                    DashboardIcon.RESTORE, DashboardIcon.CLOSE, DashboardIcon.MORE}) {
                var image = new java.awt.image.BufferedImage(44, 32, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                var g = image.createGraphics();
                button.getModel().setRollover(false);
                icon.titleButton().paintIcon(button, g, 0, 0);
                assertEquals(0, image.getRGB(6, 16));
                button.getModel().setRollover(true);
                icon.titleButton().paintIcon(button, g, 0, 0);
                g.dispose();
                assertEquals(0, image.getRGB(2, 0));
                var fill = new java.awt.Color(image.getRGB(6, 16), true);
                assertEquals(255, fill.getAlpha());
                assertEquals(icon == DashboardIcon.CLOSE, fill.getRed() > fill.getBlue());
            }
        });
    }

    @Test void acceptsStoredThemesAndDefaultsUnknownValuesToDark() {
        assertEquals(ThemeManager.DARK, ThemeManager.normalize(ThemeManager.DARK));
        assertEquals(ThemeManager.LIGHT, ThemeManager.normalize(ThemeManager.LIGHT));
        assertEquals(ThemeManager.DARK, ThemeManager.normalize("system"));
        assertEquals(ThemeManager.DARK, ThemeManager.normalize(null));
        assertEquals(ThemeManager.DARK, ThemeManager.normalize("unsupported"));
    }

    @Test void switchesFlatLafThemesAndBuildsCards() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            LookAndFeel original = UIManager.getLookAndFeel();
            try {
                assertTrue(ThemeManager.apply(ThemeManager.DARK));
                assertTrue(ThemeManager.isDark());
                assertTrue(new JLabel().getFont().getFamily().startsWith("Inter"), new JLabel().getFont().toString());
                assertEquals(15, new JLabel().getFont().getSize());
                assertEquals(32, WindowComponents.primaryButton("Применить", () -> {}).getPreferredSize().height);
                assertNotNull(WindowComponents.card("Status", new JLabel("Connected")).getPreferredSize());
                assertTrue(ThemeManager.apply(ThemeManager.LIGHT));
                assertFalse(ThemeManager.isDark());
            } finally {
                try {
                    UIManager.setLookAndFeel(original);
                } catch (UnsupportedLookAndFeelException ex) {
                    throw new AssertionError(ex);
                }
            }
        });
    }
}
