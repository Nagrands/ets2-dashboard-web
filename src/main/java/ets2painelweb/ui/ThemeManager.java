package ets2painelweb.ui;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.*;
import java.awt.*;

/** Installs a desktop theme before building Swing components. */
public final class ThemeManager {
    public static final String DARK = "dark";
    public static final String LIGHT = "light";
    private static final Font REGULAR = load("Regular");
    private static final Font SEMIBOLD = load("SemiBold");

    private static Font load(String weight) {
        try (var stream = ThemeManager.class.getResourceAsStream("/fonts/Inter-" + weight + ".ttf")) {
            return Font.createFont(Font.TRUETYPE_FONT, stream).deriveFont(15f);
        } catch (Exception ex) {
            return new Font(Font.SANS_SERIF, weight.equals("Regular") ? Font.PLAIN : Font.BOLD, 15);
        }
    }

    static Font font(boolean bold, float size) {
        return (bold ? SEMIBOLD : REGULAR).deriveFont(size);
    }

    private ThemeManager() {}

    public static String normalize(String theme) {
        return LIGHT.equals(theme) ? theme : DARK;
    }

    public static boolean apply(String theme) {
        try {
            boolean installed = switch (normalize(theme)) {
                case LIGHT -> FlatLightLaf.setup();
                default -> FlatDarkLaf.setup();
            };
            if (installed && UIManager.getLookAndFeel() instanceof com.formdev.flatlaf.FlatLaf) {
                UIDefaults defaults = UIManager.getLookAndFeelDefaults();
                defaults.put("defaultFont", new javax.swing.plaf.FontUIResource(REGULAR));
                defaults.put("ToggleButton.margin", new javax.swing.plaf.InsetsUIResource(3, 9, 3, 9));
                defaults.put("TextField.margin", new javax.swing.plaf.InsetsUIResource(7, 10, 7, 10));
                defaults.put("ToggleButton.background", new javax.swing.plaf.ColorUIResource(isDark() ? 0x101b27 : 0xf1f5f8));
                defaults.put("TextField.inactiveBackground", new javax.swing.plaf.ColorUIResource(isDark() ? 0x0b121b : 0xf1f5f8));
                defaults.put("TextArea.inactiveBackground", new javax.swing.plaf.ColorUIResource(isDark() ? 0x14202b : 0xffffff));
                defaults.put("Button.margin", new javax.swing.plaf.InsetsUIResource(3, 9, 3, 9));
                defaults.put("ComboBox.padding", new javax.swing.plaf.InsetsUIResource(6, 9, 6, 9));
                defaults.put("Button.arc", 12);
                defaults.put("Button.font", new javax.swing.plaf.FontUIResource(font(true, 14)));
                defaults.put("ToggleButton.font", new javax.swing.plaf.FontUIResource(font(true, 14)));
                defaults.put("TitlePane.iconifyIcon", DashboardIcon.MINIMIZE.titleButton());
                defaults.put("TitlePane.maximizeIcon", DashboardIcon.MAXIMIZE.titleButton());
                defaults.put("TitlePane.restoreIcon", DashboardIcon.RESTORE.titleButton());
                defaults.put("TitlePane.closeIcon", DashboardIcon.CLOSE.titleButton());
                defaults.put("Button.minimumWidth", 36);
                defaults.put("ToggleButton.arc", 12);
                defaults.put("Table.selectionBackground", new javax.swing.plaf.ColorUIResource(isDark() ? 0x173731 : 0xd9f4ed));
                defaults.put("Table.selectionForeground", defaults.getColor("Label.foreground"));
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
