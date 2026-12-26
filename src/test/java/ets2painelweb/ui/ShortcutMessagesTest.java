package ets2painelweb.ui;

import ets2painelweb.Language;
import ets2painelweb.setup.DesktopShortcut;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ShortcutMessagesTest {
    @Test void resultsFollowCurrentWindowLanguage() {
        String previous = Language.tr("ru", "en");
        try {
            for (var result : DesktopShortcut.Result.values()) {
                Language.select("ru");
                assertTrue(MainWindow.shortcutMessage(result).matches(".*[а-яА-Я].*"));
                Language.select("en");
                assertTrue(MainWindow.shortcutMessage(result).contains("shortcut"));
            }
        } finally {
            Language.select(previous);
        }
    }
}
