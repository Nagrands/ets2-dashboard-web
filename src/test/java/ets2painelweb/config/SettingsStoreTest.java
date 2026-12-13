package ets2painelweb.config;

import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class SettingsStoreTest {
    @Test void rejectedDraftCannotLeakIntoNextWrite(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("settings.json");
        var settings = PersistedSettings.load(file);
        assertTrue(settings.update(s -> s.favorites.add("digital")));
        var original = Files.move(file, dir.resolve("original"));
        Files.createDirectory(file);
        assertFalse(settings.update(s -> {
            s.telemetryHz = 60;
            s.favorites.clear();
        }));
        assertEquals(30, settings.telemetryHz);
        assertTrue(settings.favorites.contains("digital"));
        Files.delete(file);
        Files.move(original, file);
        assertTrue(settings.update(s -> s.theme = "light"));
        var restored = PersistedSettings.load(file);
        assertEquals(30, restored.telemetryHz);
        assertEquals(settings.favorites, restored.favorites);
        assertEquals("light", restored.theme);
        try (var files = Files.list(dir)) { assertEquals(1, files.count()); }
    }

    @Test void blockedParentLeavesStateIntact(@TempDir Path dir) throws Exception {
        var settings = PersistedSettings.load(Files.createFile(dir.resolve("blocked")).resolve("settings.json"));
        assertFalse(settings.update(s -> s.language = "en"));
        assertEquals("ru", settings.language);
    }
}
