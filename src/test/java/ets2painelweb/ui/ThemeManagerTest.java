package ets2painelweb.ui;

import org.junit.jupiter.api.Test;

import javax.swing.*;

import static org.junit.jupiter.api.Assertions.*;

class ThemeManagerTest {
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
                assertTrue(WindowComponents.primaryButton("Применить", () -> {}).getPreferredSize().height >= 36);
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
