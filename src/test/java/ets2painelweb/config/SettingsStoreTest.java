package ets2painelweb.config;

import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class SettingsStoreTest {
    @Test void upgradesSystemThemeAndPersistsManualSidebar(@TempDir Path home) throws Exception {
        Path file = home.resolve("settings.json");
        Files.writeString(file, """
                {"theme":"system","language":"en","telemetryHz":60,"extra":42}
                """);
        var settings = PersistedSettings.load(file);
        assertEquals("dark", settings.theme);
        assertFalse(settings.sidebarCollapsed);
        assertTrue(settings.update(s -> s.sidebarCollapsed = true));
        var loaded = PersistedSettings.load(file);
        assertTrue(loaded.sidebarCollapsed);
        assertEquals("en", loaded.language);
        assertEquals(60, loaded.telemetryHz);
        assertTrue(Files.readString(file).contains("extra"));
    }

    @Test void mapFolderIsIndependentFromPluginFolder(@TempDir Path home) throws Exception {
        Path file = home.resolve("settings.json");
        Files.writeString(file,"{\"ets2GamePath\":\"plugin\"}");
        var settings = PersistedSettings.load(file);
        assertNull(settings.routeMapPath);
        assertTrue(settings.update(s -> s.routeMapPath = "карта"));
        var loaded = PersistedSettings.load(file);
        assertEquals("карта",loaded.routeMapPath);
        assertTrue(loaded.update(s -> s.routeMapPath = null));
        assertNull(PersistedSettings.load(file).routeMapPath);
        assertEquals("plugin",PersistedSettings.load(file).ets2GamePath);
    }

    @Test void rejectedDraftCannotLeakIntoNextWrite(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("settings.json");
        var settings = PersistedSettings.load(file);
        assertTrue(settings.update(s -> s.favorites.add("premium-digital")));
        var original = Files.move(file, dir.resolve("original"));
        Files.createDirectory(file);
        assertFalse(settings.update(s -> {
            s.telemetryHz = 60;
            s.favorites.clear();
        }));
        assertEquals(30, settings.telemetryHz);
        assertTrue(settings.favorites.contains("premium-digital"));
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

    @Test void repairsFieldsWithoutDiscardingTheRest(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("settings.json");
        String raw = """
                {"language":"en","theme":null,"telemetryHz":"oops","ets2GamePath":"D:/ETS2",
                 "favorites":["digital",42,"gauges"],"checkUpdatesOnStartup":true,"extension":{"v":1}}
                """;
        Files.writeString(file, raw);
        var settings = PersistedSettings.load(file);
        assertEquals(30, settings.telemetryHz);
        assertEquals("dark", settings.theme);
        assertEquals(java.util.Set.of("premium-digital"), settings.favorites);
        assertEquals(raw, Files.readString(file));
        assertTrue(settings.update(s -> s.theme = "light"));
        assertTrue(settings.update(s -> s.telemetryHz = 60));
        var loaded = PersistedSettings.load(file);
        assertEquals("en", loaded.language);
        assertEquals("D:/ETS2", loaded.ets2GamePath);
        assertTrue(loaded.checkUpdatesOnStartup);
        assertEquals(60, loaded.telemetryHz);
        assertEquals(1, SettingsStore.JSON.readTree(file.toFile()).at("/extension/v").asInt());
        try (var backups = Files.newDirectoryStream(dir, "settings.json.*.bak")) {
            var it = backups.iterator();
            assertEquals(raw, Files.readString(it.next()));
            assertFalse(it.hasNext());
        }
    }

    @Test void savesOriginalBeforeReplacingTruncatedJson(@TempDir Path dir) throws Exception {
        Path file = Files.writeString(dir.resolve("settings.json"), "{");
        var settings = PersistedSettings.load(file);
        assertTrue(settings.update(s -> s.language = "en"));
        try (var backups = Files.newDirectoryStream(dir, "*.bak")) {
            assertEquals("{", Files.readString(backups.iterator().next()));
        }
    }
}
