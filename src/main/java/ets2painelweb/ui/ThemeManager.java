package ets2painelweb.ui;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.*;
import java.awt.*;

/** Installs a desktop theme before building Swing components. */
public final class ThemeManager {
    public static final String DARK = "dark";
    public static final String LIGHT = "light";
    public static final String SYSTEM = "system";

    private ThemeManager() {}

    public static String normalize(String theme) {
        return LIGHT.equals(theme) || SYSTEM.equals(theme) ? theme : DARK;
    }

    public static boolean apply(String theme) {
        try {
            return switch (normalize(theme)) {
                case LIGHT -> FlatLightLaf.setup();
                case SYSTEM -> {
                    UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
                    yield true;
                }
                default -> FlatDarkLaf.setup();
            };
        } catch (Exception e) {
            return false;
        }
    }

    static boolean isDark() {
        Color background = UIManager.getColor("Panel.background");
        return background != null && background.getRed() * 0.299
                + background.getGreen() * 0.587 + background.getBlue() * 0.114 < 128;
    }
}
