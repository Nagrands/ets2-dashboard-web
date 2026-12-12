package ets2painelweb.ui;

import ets2painelweb.Language;
import ets2painelweb.keys.GameKeyPressService;
import ets2painelweb.keys.KeyActionWhitelist;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.*;
import java.awt.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class KeyEditorTest {
    @Test void resetStaysInDraftAcrossLanguageChangesUntilSaved(@TempDir Path directory) throws Exception {
        Path path = directory.resolve("keys.json");
        var custom = KeyActionWhitelist.defaults().withKey("hazard", 0x23, "H");
        var service = new GameKeyPressService(custom, null, true, false, 0, 0);
        SwingUtilities.invokeAndWait(() -> {
            String language = Language.tr("ru", "en");
            try {
                Language.select("ru");
                var editor = new KeyEditor(service, path);
                JPanel ru = editor.build();
                assertFalse(button(ru, "Сохранить").isEnabled());
                button(ru, "Сброс").doClick(0);
                assertSame(custom, service.whitelist());
                assertFalse(Files.exists(path));
                Language.select("en");
                JPanel en = editor.build();
                assertTrue(button(en, "Save").isEnabled());
                button(en, "Save").doClick(0);
                assertFalse(button(en, "Save").isEnabled());
                assertTrue(editor.canClose());
            } finally {
                Language.select(language);
            }
        });
        assertEquals(0x21, service.whitelist().find("hazard").orElseThrow().scancode());
        assertEquals(service.whitelist().all(), KeyActionWhitelist.read(path).all());
    }

    private static JButton button(JPanel panel, String text) {
        return Arrays.stream(panel.getComponents()).filter(JPanel.class::isInstance)
                .flatMap(row -> Arrays.stream(((Container) row).getComponents()))
                .filter(JButton.class::isInstance).map(JButton.class::cast)
                .filter(b -> text.equals(b.getText())).findFirst().orElseThrow();
    }
}
