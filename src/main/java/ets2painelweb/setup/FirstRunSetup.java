package ets2painelweb.setup;

import static ets2painelweb.Language.tr;

import ets2painelweb.config.AppConfig;
import ets2painelweb.config.PersistedSettings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.*;
import java.awt.Component;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Optional;

public final class FirstRunSetup {

    private static final Logger LOG = LoggerFactory.getLogger(FirstRunSetup.class);

    private final AppConfig config;
    private final PersistedSettings settings;
    private final PluginInstaller plugins;
    private final LocalSubnetFirewallRule firewall;

    public FirstRunSetup(AppConfig config, PersistedSettings settings) {
        this.config = config;
        this.settings = settings;
        this.plugins = new PluginInstaller(config.pluginDll());
        this.firewall = new LocalSubnetFirewallRule(config.port());
    }

    public boolean isComplete() {
        return plugins.isUpToDateOrGameNotOwned(settings.ets2GamePath)
                && plugins.isUpToDateOrGameNotOwned(settings.atsGamePath)
                && (settings.firewallSetupHadErrors || firewall.exists());
    }

    public void installMissing(Component owner, boolean reinstallPluginsEvenIfUpToDate) {
        String ets = installPluginInGame(owner, PluginInstaller.Game.ETS2, settings.ets2GamePath,
                reinstallPluginsEvenIfUpToDate);
        String ats = installPluginInGame(owner, PluginInstaller.Game.ATS, settings.atsGamePath,
                reinstallPluginsEvenIfUpToDate);
        if (!settings.update(draft -> {
            draft.ets2GamePath = ets;
            draft.atsGamePath = ats;
        })) warnSettings(owner);

        if (!settings.firewallSetupHadErrors && !firewall.exists()) {
            int answer = JOptionPane.showConfirmDialog(owner,
                    tr("Для доступа с телефона или планшета Windows нужно открыть порт ", "To connect a phone or tablet, Windows needs to open port ")
                            + config.port() + tr(" в брандмауэре (только для локальной сети).\n", " in the firewall (local network only).\n")
                            + tr("Windows запросит права администратора. Открыть порт сейчас?", "Windows will ask for administrator permission. Open the port now?"),
                    tr("Брандмауэр", "Firewall"), JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
            if (answer == JOptionPane.YES_OPTION) {
                try {
                    firewall.createAsAdministrator();
                } catch (IOException e) {
                    LOG.error(tr("Брандмауэр", "Firewall"), e);
                    stopAskingAboutFirewall(owner);
                    JOptionPane.showMessageDialog(owner, e.getMessage(), tr("Брандмауэр", "Firewall"), JOptionPane.WARNING_MESSAGE);
                }
            } else {
                stopAskingAboutFirewall(owner);
            }
        }
    }

    private void stopAskingAboutFirewall(Component owner) {
        if (!settings.update(draft -> draft.firewallSetupHadErrors = true)) warnSettings(owner);
    }

    private void warnSettings(Component owner) {
        JOptionPane.showMessageDialog(owner, tr("Не удалось сохранить настройки. Проверьте состояние установки.",
                "Settings could not be saved. Check installation status."), "ETS2 Dashboard Web", JOptionPane.WARNING_MESSAGE);
    }

    private String installPluginInGame(Component owner, PluginInstaller.Game game, String savedPath,
                                       boolean reinstallEvenIfUpToDate) {
        if (!reinstallEvenIfUpToDate && plugins.isUpToDateOrGameNotOwned(savedPath)) return savedPath;

        Path gameFolder = null;
        if (savedPath != null && !PluginInstaller.isMarkedAsNotOwned(savedPath)
                && PluginInstaller.isGameFolder(Paths.get(savedPath)))
            gameFolder = Paths.get(savedPath);
        if (gameFolder == null) gameFolder = SteamLibraryLocator.findGameFolder(game.steamFolderName).orElse(null);

        while (gameFolder == null || !PluginInstaller.isGameFolder(gameFolder)) {
            int answer = JOptionPane.showConfirmDialog(owner,
                    tr("Не найдена папка игры ", "Game folder not found for ") + game.steamFolderName + ".\n"
                            + tr("Если игры нет, нажмите «Отмена».\n", "If you do not own this game, click Cancel to skip it.\n")
                            + tr("Иначе нажмите ОК и выберите папку, например:\n", "Otherwise click OK and select the folder, for example:\n")
                            + "D:\\STEAM\\steamapps\\common\\" + game.steamFolderName,
                    game.shortName, JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
            if (answer != JOptionPane.OK_OPTION) return PluginInstaller.GAME_NOT_OWNED_PATH_MARKER;
            Optional<Path> chosen = askUserForFolder(owner, tr("Папка игры ", "Game folder for ") + game.steamFolderName);
            if (chosen.isEmpty()) return PluginInstaller.GAME_NOT_OWNED_PATH_MARKER;
            gameFolder = chosen.get();
        }

        try {
            plugins.install(gameFolder);
            LOG.info(tr("Установлен плагин для {} ({})", "Installed plugin for {} ({})"), game.shortName, gameFolder);
        } catch (IOException e) {
            LOG.error(tr("Ошибка установки плагина для {}", "Plugin installation failed for {}"), game.shortName, e);
            JOptionPane.showMessageDialog(owner, tr("Не удалось установить плагин для ", "Could not install plugin for ") + game.steamFolderName
                    + ":\n" + e.getMessage(), tr("Плагин", "Plugin"), JOptionPane.ERROR_MESSAGE);
        }
        return gameFolder.toString();
    }

    public void uninstallPluginsAndFirewallRule(Component owner) {
        StringBuilder errors = new StringBuilder();
        for (String gamePath : new String[]{settings.ets2GamePath, settings.atsGamePath}) {
            try {
                plugins.uninstallByRenamingToBackup(gamePath);
            } catch (IOException e) {
                errors.append(e.getMessage()).append('\n');
            }
        }
        if (firewall.exists()) {
            try {
                firewall.deleteAsAdministrator();
            } catch (IOException e) {
                errors.append(e.getMessage()).append('\n');
            }
        }
        if (!settings.update(draft -> {
            draft.ets2GamePath = null;
            draft.atsGamePath = null;
            draft.firewallSetupHadErrors = false;
        })) errors.append(tr("Не удалось сохранить настройки.", "Failed to save settings."));
        if (errors.length() > 0)
            JOptionPane.showMessageDialog(owner, errors.toString(), tr("Удаление", "Uninstall"), JOptionPane.WARNING_MESSAGE);
        else
            JOptionPane.showMessageDialog(owner, tr("Плагин и правило брандмауэра удалены.", "Plugin and firewall rule removed."), tr("Удаление", "Uninstall"),
                    JOptionPane.INFORMATION_MESSAGE);
    }

    private static Optional<Path> askUserForFolder(Component owner, String title) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle(title);
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setAcceptAllFileFilterUsed(false);
        return chooser.showOpenDialog(owner) == JFileChooser.APPROVE_OPTION
                ? Optional.of(chooser.getSelectedFile().toPath()) : Optional.empty();
    }
}
