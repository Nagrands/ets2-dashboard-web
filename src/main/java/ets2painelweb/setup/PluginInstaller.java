package ets2painelweb.setup;

import static ets2painelweb.Language.tr;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

public final class PluginInstaller {

    private static final Logger LOG = LoggerFactory.getLogger(PluginInstaller.class);

    public static final String GAME_NOT_OWNED_PATH_MARKER = "N/A";
    public static final String DLL_NAME = "ets2-telemetry-server.dll";
    public static final String BACKUP_NAME_AFTER_UNINSTALL = DLL_NAME.replace(".dll", ".bak");

    public enum Game {
        ETS2("ETS2", "Euro Truck Simulator 2"),
        ATS("ATS", "American Truck Simulator");

        public final String shortName;
        public final String steamFolderName;

        Game(String shortName, String steamFolderName) {
            this.shortName = shortName;
            this.steamFolderName = steamFolderName;
        }
    }

    private final Path bundledDll;

    public PluginInstaller(Path bundledDll) {
        this.bundledDll = bundledDll;
    }

    public static boolean isGameFolder(Path gamePath) {
        return gamePath != null
                && Files.isRegularFile(gamePath.resolve("base.scs"))
                && Files.isDirectory(gamePath.resolve("bin"));
    }

    public static boolean isMarkedAsNotOwned(String gamePath) {
        return GAME_NOT_OWNED_PATH_MARKER.equals(gamePath);
    }

    public static Path pluginDllInsideGame(Path gamePath) {
        return gamePath.resolve("bin").resolve("win_x64").resolve("plugins").resolve(DLL_NAME);
    }

    public boolean isUpToDateOrGameNotOwned(String gamePath) {
        if (isMarkedAsNotOwned(gamePath)) return true;
        if (gamePath == null || gamePath.isBlank()) return false;
        Path game = Paths.get(gamePath);
        if (!isGameFolder(game)) return false;
        Path installed = pluginDllInsideGame(game);
        try {
            return Files.isRegularFile(installed) && md5Hex(installed).equals(md5Hex(bundledDll));
        } catch (IOException e) {
            return false;
        }
    }

    public void install(Path gamePath) throws IOException {
        Path target = pluginDllInsideGame(gamePath);
        LOG.info(tr("Копирование плагина в {}", "Copying plugin to {}"), target);
        try {
            Files.createDirectories(target.getParent());
            Files.copy(bundledDll, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (AccessDeniedException protectedFolder) {
            copyAsAdministrator(target, protectedFolder);
        }
    }

    private void copyAsAdministrator(Path target, AccessDeniedException cause) throws IOException {
        int exitCode = WindowsCommandRunner.runAsAdministratorWithUacPromptAndWait("cmd.exe", List.of("/c",
                "mkdir \"" + target.getParent() + "\" 2>nul & copy /y \"" + bundledDll + "\" \"" + target + "\""));
        if (exitCode != 0 || !Files.isRegularFile(target))
            throw new IOException(tr("Нет прав для копирования плагина в ", "Permission denied copying plugin to ") + target, cause);
    }

    public void uninstallByRenamingToBackup(String gamePath) throws IOException {
        if (isMarkedAsNotOwned(gamePath) || gamePath == null || gamePath.isBlank()) return;
        Path dll = pluginDllInsideGame(Paths.get(gamePath));
        if (!Files.exists(dll)) return;
        Path backup = dll.resolveSibling(BACKUP_NAME_AFTER_UNINSTALL);
        LOG.info(tr("Удаление плагина из {}", "Removing plugin from {}"), dll);
        try {
            Files.move(dll, backup, StandardCopyOption.REPLACE_EXISTING);
        } catch (AccessDeniedException e) {
            int exitCode = WindowsCommandRunner.runAsAdministratorWithUacPromptAndWait("cmd.exe",
                    List.of("/c", "move /y \"" + dll + "\" \"" + backup + "\""));
            if (exitCode != 0) throw new IOException(tr("Нет прав для удаления ", "Permission denied removing ") + dll, e);
        }
    }

    static String md5Hex(Path file) throws IOException {
        try {
            MessageDigest md5 = MessageDigest.getInstance("MD5");
            return HexFormat.of().formatHex(md5.digest(Files.readAllBytes(file)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
