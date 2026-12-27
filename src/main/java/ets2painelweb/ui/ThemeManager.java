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

    private static void colors(UIDefaults defaults, Color color, String... keys) {
        var resource = new javax.swing.plaf.ColorUIResource(color);
        for (String key : keys) defaults.put(key, resource);
    }

    private static Color tone(int dark, int light) { return new Color(isDark() ? dark : light); }

    static Color canvas() { return tone(0x111318, 0xf3f5f8); }
    static Color card() { return tone(0x1c2029, 0xffffff); }
    static Color blue() { return tone(0x528bff, 0x2563eb); }
    static Color link() { return tone(0x91b7ff, 0x1d4ed8); }
    static Color selected() { return tone(0x203455, 0xe2ecff); }
    static Color hover() { return tone(0x292f3c, 0xeff3fa); }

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
                defaults.put("Button.margin", new javax.swing.plaf.InsetsUIResource(3, 9, 3, 9));
                defaults.put("ComboBox.padding", new javax.swing.plaf.InsetsUIResource(6, 9, 6, 9));
                defaults.put("Button.arc", 10);
                defaults.put("Button.font", new javax.swing.plaf.FontUIResource(font(true, 14)));
                defaults.put("ToggleButton.font", new javax.swing.plaf.FontUIResource(font(true, 14)));
                defaults.put("TitlePane.iconifyIcon", DashboardIcon.MINIMIZE.titleButton());
                defaults.put("TitlePane.maximizeIcon", DashboardIcon.MAXIMIZE.titleButton());
                defaults.put("TitlePane.restoreIcon", DashboardIcon.RESTORE.titleButton());
                defaults.put("TitlePane.closeIcon", DashboardIcon.CLOSE.titleButton());
                defaults.put("Button.minimumWidth", 36);
                defaults.put("ToggleButton.arc", 10);
                defaults.put("ProgressBar.arc", 8);
                defaults.put("Component.arc", 10);
                defaults.put("TextComponent.arc", 10);
                defaults.put("Button.focusWidth", 1);
                colors(defaults, canvas(), "Panel.background", "Viewport.background", "ScrollPane.background",
                        "MenuBar.background", "TitlePane.background", "RootPane.background",
                        "TextField.inactiveBackground", "ToggleButton.background");
                colors(defaults, card(), "TextArea.inactiveBackground", "Table.background", "List.background");
                colors(defaults, tone(0x252a35, 0xffffff), "TextField.background", "Button.background",
                        "TextArea.background", "ComboBox.background");
                colors(defaults, tone(0xf1f4f9, 0x18202d), "Label.foreground", "Button.foreground",
                        "ToggleButton.foreground", "CheckBox.foreground", "RadioButton.foreground",
                        "TextField.foreground", "List.foreground", "Table.foreground", "TextArea.foreground",
                        "ComboBox.foreground", "Table.selectionForeground", "List.selectionForeground",
                        "ToggleButton.selectedForeground");
                colors(defaults, selected(), "Table.selectionBackground", "List.selectionBackground",
                        "ToggleButton.selectedBackground");
                colors(defaults, hover(), "Button.hoverBackground", "ToggleButton.hoverBackground");
                colors(defaults, tone(0x303e59, 0xd5e4ff), "Button.pressedBackground", "ToggleButton.pressedBackground");
                colors(defaults, blue(), "Component.focusColor", "Component.focusedBorderColor",
                        "Button.focusedBorderColor", "ProgressBar.foreground", "CheckBox.icon.selectedBackground",
                        "CheckBox.icon.selectedBorderColor", "RadioButton.icon.centerColor");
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
