package ets2painelweb.setup;

import ets2painelweb.config.PersistedSettings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static ets2painelweb.setup.GamePlugins.PluginState.*;
import static ets2painelweb.setup.PluginInstaller.*;
import static ets2painelweb.setup.PluginInstaller.Game.*;
import static org.junit.jupiter.api.Assertions.*;

class GamePluginsTest {
    @TempDir Path home;

    private Path game(String exe) throws IOException {
        Path folder = home.resolve(exe);
        Files.createDirectories(folder.resolve("bin/win_x64"));
        Files.createFile(folder.resolve("base.scs"));
        Files.createFile(folder.resolve("bin/win_x64/" + exe + ".exe"));
        return folder;
    }

    @Test void maintainsGamesIndependentlyAndSkipsRemovedPluginOnRestart() throws IOException {
        Path settingsFile = home.resolve("settings.json");
        var settings = PersistedSettings.load(settingsFile);
        settings.firewallSetupHadErrors = true;
        Path source = Files.writeString(home.resolve(DLL_NAME), "test plugin");
        var plugins = new GamePlugins(source, settings);
        Path ets = game("eurotrucks2");
        Path ats = game("amtrucks");
        assertEquals(UNSET, plugins.inspect(ETS2, plugins.folder(ETS2)));
        assertEquals(MISSING, plugins.inspect(ETS2, ets.toString()));
        assertEquals(INVALID_FOLDER, plugins.inspect(ETS2, ats.toString()));
        assertThrows(IOException.class, () -> plugins.install(ETS2, ats));
        assertFalse(Files.exists(pluginDllInsideGame(ats)));
        plugins.install(ETS2, ets);
        plugins.install(ATS, ats);
        assertEquals(CURRENT, plugins.inspect(ETS2, plugins.folder(ETS2)));
        Files.writeString(pluginDllInsideGame(ets), "old");
        assertEquals(DIFFERENT, plugins.inspect(ETS2, plugins.folder(ETS2)));
        plugins.install(ETS2, ets);
        plugins.remove(ETS2);
        assertFalse(Files.exists(pluginDllInsideGame(ets)));
        assertEquals("test plugin", Files.readString(pluginDllInsideGame(ets).resolveSibling(BACKUP_NAME_AFTER_UNINSTALL)));
        var saved = PersistedSettings.load(settingsFile);
        assertTrue(isMarkedAsNotOwned(saved.ets2GamePath));
        assertTrue(new PluginInstaller(source).isUpToDateOrGameNotOwned(saved.ets2GamePath));
        assertEquals(ats.toString(), saved.atsGamePath);
        assertTrue(saved.firewallSetupHadErrors);
        assertEquals(CURRENT, plugins.inspect(ATS, saved.atsGamePath));
    }

    @Test void missingSourceDoesNotOverwriteExistingPluginOrSettings() throws IOException {
        Path folder = game("amtrucks");
        Path dll = pluginDllInsideGame(folder);
        Files.createDirectories(dll.getParent());
        Files.writeString(dll, "old");
        var settings = new PersistedSettings();
        var plugins = new GamePlugins(home.resolve("missing"), settings);
        assertEquals(NO_SOURCE, plugins.inspect(ATS, folder.toString()));
        assertThrows(IOException.class, () -> plugins.install(ATS, folder));
        assertEquals("old", Files.readString(dll));
        assertNull(settings.atsGamePath);
    }
}
