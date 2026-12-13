package ets2painelweb;

import ets2painelweb.config.PersistedSettings;
import ets2painelweb.keys.GameKeyPressService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class LanguageTest {
    @AfterEach void reset() { Language.select("ru"); }

    @Test void upgradesExistingSettingsWithoutLosingGamePaths(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("settings.json");
        Files.writeString(file, "{\"ets2GamePath\":\"D:/Games/ETS2\"}");
        var settings = PersistedSettings.load(file);
        assertEquals("ru", settings.language);
        assertEquals("dark", settings.theme);
        assertFalse(settings.checkUpdatesOnStartup);
        assertTrue(settings.update(draft -> {
            draft.checkUpdatesOnStartup = true;
            draft.language = "en";
            draft.theme = "light";
        }));
        var restored = PersistedSettings.load(file);
        assertTrue(restored.checkUpdatesOnStartup);
        assertEquals("en", restored.language);
        assertEquals("light", restored.theme);
        assertEquals("D:/Games/ETS2", restored.ets2GamePath);
    }

    @Test void languageChangesApplyToExistingErrors() {
        var result = GameKeyPressService.Result.UNKNOWN_ACTION;
        Language.select("en");
        assertEquals("Unknown action", result.message());
        Language.select("unsupported");
        assertEquals("Неизвестная команда", result.message());
        assertEquals(404, result.httpStatus);
    }
}
