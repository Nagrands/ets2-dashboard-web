package ets2painelweb.ui;

import org.junit.jupiter.api.Test;

import javax.swing.*;
import java.awt.event.KeyEvent;

import static java.awt.event.KeyEvent.*;
import static org.junit.jupiter.api.Assertions.*;

class KeyboardKeyTest {
    @Test void mapsUsKeysAndRejectsCombinationsAndExtendedKeys() {
        assertEquals(0x23, key(VK_H, KEY_LOCATION_STANDARD, 0).scan());
        assertEquals(0x1C, key(VK_ENTER, KEY_LOCATION_STANDARD, 0).scan());
        assertEquals(0x58, key(VK_F12, KEY_LOCATION_STANDARD, 0).scan());
        assertEquals(0x4F, key(VK_NUMPAD1, KEY_LOCATION_NUMPAD, 0).scan());
        assertNull(key(VK_H, KEY_LOCATION_STANDARD, CTRL_DOWN_MASK));
        assertNull(key(VK_ENTER, KEY_LOCATION_NUMPAD, 0));
        assertNull(key(VK_LEFT, KEY_LOCATION_STANDARD, 0));
        assertNull(key(VK_ALT, KEY_LOCATION_RIGHT, 0));
        assertEquals(KeyboardKey.KEYS.size(), KeyboardKey.KEYS.stream().map(KeyboardKey::scan).distinct().count());
    }

    private KeyboardKey key(int code, int location, int modifiers) {
        return KeyboardKey.from(new KeyEvent(new JTextField(), KEY_PRESSED, 0, modifiers, code, CHAR_UNDEFINED, location));
    }
}
