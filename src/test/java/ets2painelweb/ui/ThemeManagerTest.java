package ets2painelweb.ui;

import org.junit.jupiter.api.Test;

import javax.swing.*;

import static org.junit.jupiter.api.Assertions.*;

class ThemeManagerTest {
    @Test void acceptsStoredThemesAndDefaultsUnknownValuesToDark() {
        assertEquals(ThemeManager.DARK, ThemeManager.normalize(ThemeManager.DARK));
        assertEquals(ThemeManager.LIGHT, ThemeManager.normalize(ThemeManager.LIGHT));
        assertEquals(ThemeManager.SYSTEM, ThemeManager.normalize(ThemeManager.SYSTEM));
        assertEquals(ThemeManager.DARK, ThemeManager.normalize(null));
        assertEquals(ThemeManager.DARK, ThemeManager.normalize("unsupported"));
    }

    @Test void switchesFlatLafThemesAndBuildsCards() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            LookAndFeel original = UIManager.getLookAndFeel();
            try {
                assertTrue(ThemeManager.apply(ThemeManager.DARK));
                assertTrue(ThemeManager.isDark());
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
