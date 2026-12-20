package ets2painelweb.setup;

import ets2painelweb.config.PersistedSettings;
import ets2painelweb.setup.PluginInstaller.Game;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static ets2painelweb.Language.tr;
import static ets2painelweb.setup.PluginInstaller.*;

/** Per-game maintenance, independent of the shared firewall rule. */
public final class GamePlugins {
    public enum PluginState { UNSET, INVALID_FOLDER, MISSING, CURRENT, DIFFERENT, NO_SOURCE, UNREADABLE }

    private final Path bundled;
    private final PluginInstaller installer;
    private final PersistedSettings settings;

    public GamePlugins(Path bundled, PersistedSettings settings) {
        this.bundled = bundled;
        this.installer = new PluginInstaller(bundled);
        this.settings = settings;
    }

    public String folder(Game game) {
        String path = game == Game.ETS2 ? settings.ets2GamePath : settings.atsGamePath;
        return path == null || isMarkedAsNotOwned(path) ? "" : path;
    }

    private void remember(Game game, String path) throws IOException {
        if (!settings.update(draft -> {
            if (game == Game.ETS2) draft.ets2GamePath = path;
            else draft.atsGamePath = path;
        })) throw new IOException(tr("Файлы плагина изменены, но путь не сохранён.",
                "Plugin files changed, but the path could not be saved."));
    }

    static Path executable(Game game, Path folder) {
        String executable = game == Game.ETS2 ? "eurotrucks2.exe" : "amtrucks.exe";
        return folder.resolve("bin/win_x64").resolve(executable);
    }

    static boolean matches(Game game, Path folder) {
        return isGameFolder(folder) && Files.isRegularFile(executable(game,folder));
    }

    public PluginState inspect(Game game, String folder) {
        if (folder.isBlank()) return PluginState.UNSET;
        Path path = Path.of(folder);
        if (!matches(game, path)) return PluginState.INVALID_FOLDER;
        Path dll = pluginDllInsideGame(path);
        if (Files.notExists(dll)) return PluginState.MISSING;
        if (!Files.isRegularFile(dll)) return PluginState.UNREADABLE;
        if (!Files.isRegularFile(bundled)) return PluginState.NO_SOURCE;
        try {
            return Files.mismatch(bundled, dll) == -1 ? PluginState.CURRENT : PluginState.DIFFERENT;
        } catch (IOException e) {
            return PluginState.UNREADABLE;
        }
    }

    public void install(Game game, Path folder) throws IOException {
        if (!matches(game, folder)) throw new IOException(tr("Выберите папку игры ", "Select the game folder for ") + game.shortName);
        if (!Files.isRegularFile(bundled)) throw new IOException(tr("В комплекте нет DLL плагина.", "Bundled plugin DLL missing."));
        installer.install(folder);
        if (inspect(game, folder.toString()) != PluginState.CURRENT)
            throw new IOException(tr("Не удалось проверить установленную DLL.", "Could not verify the installed DLL."));
        remember(game, folder.toString());
    }

    public void remove(Game game) throws IOException {
        String saved = folder(game);
        if (saved.isBlank() || !matches(game, Path.of(saved)))
            throw new IOException(tr("Проверьте папку игры.", "Check the game folder."));
        Path dll = pluginDllInsideGame(Path.of(saved));
        if (!Files.isRegularFile(dll)) throw new IOException(tr("DLL плагина недоступна.", "Plugin DLL unavailable."));
        installer.uninstallByRenamingToBackup(saved);
        if (!Files.notExists(dll)) throw new IOException(tr("Не удалось удалить DLL.", "Could not remove DLL."));
        // The first-run wizard must not reinstall a deliberately removed plugin.
        remember(game, GAME_NOT_OWNED_PATH_MARKER);
    }
}
