package ets2painelweb.ui;

import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;

import static java.awt.event.KeyEvent.*;

/** Single, non-extended keys in US physical layout order. */
record KeyboardKey(String name, int scan, int vk) {
    static final List<KeyboardKey> KEYS = build();

    private static List<KeyboardKey> build() {
        List<KeyboardKey> keys = new ArrayList<>();
        row(keys, 0x10, "QWERTYUIOP");
        row(keys, 0x1E, "ASDFGHJKL");
        row(keys, 0x2C, "ZXCVBNM");
        row(keys, 0x02, "1234567890");
        keys.add(new KeyboardKey("Space", 0x39, VK_SPACE));
        keys.add(new KeyboardKey("Enter", 0x1C, VK_ENTER));
        keys.add(new KeyboardKey("Tab", 0x0F, VK_TAB));
        keys.add(new KeyboardKey("Backspace", 0x0E, VK_BACK_SPACE));
        keys.add(new KeyboardKey("Esc", 0x01, VK_ESCAPE));
        keys.add(new KeyboardKey("Caps Lock", 0x3A, VK_CAPS_LOCK));
        keys.add(new KeyboardKey("L Shift", 0x2A, VK_SHIFT));
        keys.add(new KeyboardKey("R Shift", 0x36, VK_SHIFT));
        keys.add(new KeyboardKey("L Ctrl", 0x1D, VK_CONTROL));
        keys.add(new KeyboardKey("L Alt", 0x38, VK_ALT));
        row(keys, 0x0C, "-=");
        row(keys, 0x1A, "[]");
        row(keys, 0x33, ",./");
        keys.add(new KeyboardKey(";", 0x27, VK_SEMICOLON));
        keys.add(new KeyboardKey("'", 0x28, VK_QUOTE));
        keys.add(new KeyboardKey("`", 0x29, VK_BACK_QUOTE));
        keys.add(new KeyboardKey("\\", 0x2B, VK_BACK_SLASH));
        for (int i = 0; i < 12; i++)
            keys.add(new KeyboardKey("F" + (i + 1), i < 10 ? 0x3B + i : 0x57 + i - 10, VK_F1 + i));
        int[] numpad = {0x52, 0x4F, 0x50, 0x51, 0x4B, 0x4C, 0x4D, 0x47, 0x48, 0x49};
        for (int i = 0; i < numpad.length; i++)
            keys.add(new KeyboardKey("Num " + i, numpad[i], VK_NUMPAD0 + i));
        keys.add(new KeyboardKey("Num .", 0x53, VK_DECIMAL));
        keys.add(new KeyboardKey("Num +", 0x4E, VK_ADD));
        keys.add(new KeyboardKey("Num -", 0x4A, VK_SUBTRACT));
        keys.add(new KeyboardKey("Num *", 0x37, VK_MULTIPLY));
        return List.copyOf(keys);
    }

    private static void row(List<KeyboardKey> keys, int start, String letters) {
        for (int i = 0; i < letters.length(); i++)
            keys.add(new KeyboardKey(letters.substring(i, i + 1), start + i, letters.charAt(i)));
    }

    static KeyboardKey from(KeyEvent event) {
        int vk = event.getKeyCode();
        if (event.getModifiersEx() != 0 || vk == VK_SHIFT || vk == VK_ALT || vk == VK_CONTROL) return null;
        if (event.getKeyLocation() == KEY_LOCATION_NUMPAD && (vk == VK_ENTER || vk == VK_SLASH)) return null;
        return KEYS.stream().filter(k -> k.vk == vk).findFirst().orElse(null);
    }

    @Override public String toString() { return "%s   ·   0x%02X".formatted(name, scan); }
}
