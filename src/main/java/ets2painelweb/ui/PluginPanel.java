package ets2painelweb.ui;

import ets2painelweb.setup.GamePlugins;
import ets2painelweb.setup.GamePlugins.PluginState;
import ets2painelweb.setup.PluginInstaller.Game;

import javax.swing.*;
import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.ExecutionException;

import static ets2painelweb.Language.tr;
import static ets2painelweb.ui.WindowComponents.*;

final class PluginPanel {
    private final GamePlugins plugins;
    private final Game game;
    private final EventLog events;
    private final JTextField path = readOnlyField();
    private final JLabel status = new JLabel(" ");
    private final JButton install = button(tr("Переустановить", "Reinstall"), () -> install(false));
    private final JButton remove = button(tr("Удалить…", "Remove…"), this::remove);
    private int revision;

    PluginPanel(GamePlugins plugins, Game game, EventLog events) {
        this.events = events;
        this.plugins = plugins;
        this.game = game;
    }

    JPanel panel() {
        status.setIcon(DashboardIcon.DOT);
        status.setFont(ThemeManager.font(true, 14));
        return card(game.steamFolderName, status, label(tr("Папка игры", "Game folder"), 13, false), path, actions(install,
                button(tr("Выбрать папку…", "Choose folder…"), () -> install(true)), remove));
    }

    void refresh() {
        int request = ++revision;
        String folder = plugins.folder(game);
        path.setText(folder.isBlank() ? tr("Папка не выбрана", "No folder selected") : folder);
        path.setToolTipText(folder);
        status.setText(tr("Проверка…", "Checking…"));
        install.setEnabled(false);
        remove.setEnabled(false);
        new SwingWorker<PluginState, Void>() {
            @Override protected PluginState doInBackground() { return plugins.inspect(game, folder); }

            @Override protected void done() {
                if (request != revision) return;
                try {
                    showState(get());
                } catch (InterruptedException | ExecutionException e) {
                    showState(PluginState.UNREADABLE);
                }
            }
        }.execute();
    }

    private void showState(PluginState state) {
        status.setText(switch (state) {
            case UNSET -> tr("Игра не настроена", "Game not configured");
            case INVALID_FOLDER -> tr("Проверьте папку игры и версию x64", "Check the game folder and x64 executable");
            case MISSING -> tr("Плагин не установлен", "Plugin not installed");
            case CURRENT -> tr("Установлен плагин из комплекта", "Bundled plugin installed");
            case DIFFERENT -> tr("Установленная DLL отличается от комплектной", "Installed DLL differs from the bundled version");
            case NO_SOURCE -> tr("Плагин установлен, но в комплекте нет DLL", "Plugin installed, bundled DLL missing");
            case UNREADABLE -> tr("Не удалось проверить плагин", "Could not check plugin");
        });
        status.setForeground(state == PluginState.CURRENT ? successColor() : warningColor());
        install.setText(state == PluginState.MISSING ? tr("Установить", "Install") : tr("Переустановить", "Reinstall"));
        primary(install, state == PluginState.MISSING);
        remove.setVisible(state == PluginState.CURRENT || state == PluginState.DIFFERENT || state == PluginState.NO_SOURCE);
        install.setEnabled(state == PluginState.MISSING || state == PluginState.CURRENT || state == PluginState.DIFFERENT);
        remove.setEnabled(state == PluginState.CURRENT || state == PluginState.DIFFERENT || state == PluginState.NO_SOURCE);
    }

    private void install(boolean chooseFolder) {
        Path folder;
        if (chooseFolder) {
            JFileChooser chooser = new JFileChooser();
            chooser.setDialogTitle(game.steamFolderName);
            chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            if (chooser.showOpenDialog(status) != JFileChooser.APPROVE_OPTION) return;
            folder = chooser.getSelectedFile().toPath();
        } else {
            folder = Path.of(plugins.folder(game));
        }
        if (!confirm(tr("Установить плагин с заменой существующей DLL?", "Install the plugin and replace any existing DLL?"), folder.toString())) return;
        String name = game.shortName;
        try {
            plugins.install(game, folder);
            events.add(EventLog.Level.SUCCESS, () -> name + " · " + tr("Плагин установлен", "Plugin installed"));
        } catch (IOException e) {
            events.add(EventLog.Level.ERROR, () -> name + " · " + tr("Ошибка установки плагина", "Plugin installation failed"));
            JOptionPane.showMessageDialog(status, e.getMessage(), game.shortName, JOptionPane.ERROR_MESSAGE);
        }
        refresh();
    }

    private void remove() {
        String question = tr("Удалить плагин из ", "Remove plugin from ") + game.shortName + "?";
        String cancel = tr("Отмена", "Cancel");
        String delete = tr("Удалить плагин", "Remove plugin");
        JLabel warning = label(tr("Существующий файл .bak будет заменён.", "Any existing .bak will be replaced."), 14, true);
        warning.setForeground(warningColor());
        warning.setIcon(DashboardIcon.WARNING);
        JTextField target = readOnlyField();
        target.setText(plugins.folder(game));
        target.setCaretPosition(0);
        Object[] contents = {label(question, 18, true), tr("Другая игра и правило брандмауэра не изменятся.",
                "The other game and the firewall rule will be unchanged."), target, warning};
        if (JOptionPane.showOptionDialog(status, contents, game.steamFolderName, JOptionPane.DEFAULT_OPTION,
                JOptionPane.PLAIN_MESSAGE, null, new Object[]{cancel, delete}, cancel) != 1) return;
        String name = game.shortName;
        try {
            plugins.remove(game);
            events.add(EventLog.Level.SUCCESS, () -> name + " · " + tr("Плагин удалён", "Plugin removed"));
        } catch (IOException e) {
            events.add(EventLog.Level.ERROR, () -> name + " · " + tr("Ошибка удаления плагина", "Plugin removal failed"));
            JOptionPane.showMessageDialog(status, e.getMessage(), game.shortName, JOptionPane.ERROR_MESSAGE);
        }
        refresh();
    }

    private boolean confirm(String question, String folder) {
        return JOptionPane.showConfirmDialog(status, question + "\n" + folder, game.steamFolderName,
                JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION;
    }
}
