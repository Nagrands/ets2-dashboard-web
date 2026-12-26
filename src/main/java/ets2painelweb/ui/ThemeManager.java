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
            boolean installed = switch (normalize(theme)) {
                case LIGHT -> FlatLightLaf.setup();
                case SYSTEM -> {
                    UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
                    yield true;
                }
                default -> FlatDarkLaf.setup();
            };
            if (installed && UIManager.getLookAndFeel() instanceof com.formdev.flatlaf.FlatLaf) {
                UIDefaults defaults = UIManager.getLookAndFeelDefaults();
                defaults.put("Button.arc", 10);
                var accent = new javax.swing.plaf.ColorUIResource(isDark() ? 0x62dfcc : 0x00766b);
                defaults.put("Component.focusColor", accent);
                defaults.put("ProgressBar.foreground", accent);
                defaults.put("ProgressBar.arc", 8);
                defaults.put("ToggleButton.selectedBackground",
                        new javax.swing.plaf.ColorUIResource(isDark() ? 0x193a37 : 0xd7f4ef));
                defaults.put("Component.arc", 12);
                defaults.put("TextComponent.arc", 10);
                defaults.put("Button.focusWidth", 1);
                if (isDark()) {
                    var background = new javax.swing.plaf.ColorUIResource(0x0b1117);
                    var foreground = new javax.swing.plaf.ColorUIResource(0xf1f6fa);
                    for (String key : new String[]{"Panel.background", "Viewport.background", "ScrollPane.background",
                            "MenuBar.background", "TitlePane.background", "RootPane.background"})
                        defaults.put(key, background);
                    for (String key : new String[]{"Label.foreground", "Button.foreground", "ToggleButton.foreground",
                            "CheckBox.foreground", "RadioButton.foreground", "TextField.foreground", "List.foreground"})
                        defaults.put(key, foreground);
                    for (String key : new String[]{"TextField.background", "List.background", "Button.background",
                            "TextArea.background", "ComboBox.background"})
                        defaults.put(key, new javax.swing.plaf.ColorUIResource(0x1b2b36));
                }
            }
            return installed;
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
