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

    private boolean localOnly() { return settings.bindIp.startsWith("127."); }

    public boolean isComplete() {
        return plugins.isUpToDateOrGameNotOwned(settings.ets2GamePath)
                && plugins.isUpToDateOrGameNotOwned(settings.atsGamePath)
                && (localOnly() || settings.firewallSetupHadErrors || firewall.exists());
    }

    private final class GameChoice {
        final PluginInstaller.Game game;
        final JCheckBox select = new JCheckBox();
        final JButton browse = new JButton(tr("Папка…","Folder…"));
        final JPanel row = new JPanel(new java.awt.BorderLayout(12,0));
        final String original;
        Path folder;
        boolean current;

        GameChoice(PluginInstaller.Game game, String saved, boolean manual) {
            this.game = game;
            original = saved;
            row.add(select, java.awt.BorderLayout.CENTER);
            row.add(browse, java.awt.BorderLayout.EAST);
            boolean skipped = PluginInstaller.isMarkedAsNotOwned(saved);
            Path detected = null;
            if (saved!=null && !saved.isBlank() && !skipped) {
                try { detected = Path.of(saved); }
                catch (java.nio.file.InvalidPathException ignored) { /* allow manual recovery */ }
            }
            if ((manual || !skipped) && !GamePlugins.matches(game,detected))
                detected = SteamLibraryLocator.findGameFolder(game.steamFolderName).orElse(null);
            setFolder(detected, !skipped);
            browse.addActionListener(e -> askUserForFolder(row,game.steamFolderName).ifPresent(path -> {
                if (GamePlugins.matches(game,path)) setFolder(path,true);
                else JOptionPane.showMessageDialog(row,tr("Проверьте папку игры ","Check the game folder for ")+game.shortName);
            }));
        }

        void setFolder(Path path, boolean autoSelect) {
            folder = GamePlugins.matches(game,path) ? path : null;
            current = folder!=null && plugins.isUpToDateOrGameNotOwned(folder.toString());
            select.setEnabled(folder!=null && !current);
            select.setSelected(autoSelect && select.isEnabled());
            select.setText(game.shortName+" · "+(folder==null ? tr("выберите папку","choose folder")
                    : current ? tr("плагин актуален","plugin current") : tr("установить плагин","install plugin")));
            select.setToolTipText(folder==null ? null : folder.toString());
        }

        String savedPath() {
            if (current || select.isSelected()) return folder.toString();
            return original!=null && !original.isBlank() ? original : PluginInstaller.GAME_NOT_OWNED_PATH_MARKER;
        }
    }

    public void installMissing(Component owner, boolean manual) {
        String title=tr("Настройка ETS2 Dashboard Web","ETS2 Dashboard Web setup");
        var ets = new GameChoice(PluginInstaller.Game.ETS2,settings.ets2GamePath,manual);
        var ats = new GameChoice(PluginInstaller.Game.ATS,settings.atsGamePath,manual);
        boolean exists=firewall.exists();
        var lan=new JCheckBox(tr("Доступ из локальной подсети","Local subnet access")+" · TCP "+config.port()
                +(exists ? tr(" · правило есть"," · rule exists") : ""), !exists && !settings.firewallSetupHadErrors);
        lan.setEnabled(!exists && !localOnly());
        if (localOnly()) { lan.setSelected(false); lan.setVisible(false); }
        Object[] fields={tr("Выберите действия. Перед заменой плагина закройте игру.",
                "Select actions. Close the game before replacing a plugin."),ets.row,ats.row,lan,
                tr("При необходимости Windows запросит права один раз.",
                        "Windows will request administrator permission once if needed.")};
        while (JOptionPane.showConfirmDialog(owner,fields,title,JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE)==JOptionPane.OK_OPTION) {
            var batch=new SetupBatch(config.pluginDll(),SetupBatch::elevate);
            var actions=new java.util.ArrayList<JCheckBox>();
            for (var choice : java.util.List.of(ets,ats)) {
                if (choice.select.isSelected()) {
                    actions.add(choice.select);
                    batch.plugin(choice.game,choice.folder);
                }
            }
            if (lan.isSelected()) {
                actions.add(lan);
                batch.firewall(firewall);
            }
            var errors=batch.run();
            String etsPath=ets.savedPath(), atsPath=ats.savedPath();
            boolean skipFirewall=lan.isEnabled() && !lan.isSelected();
            if (!settings.update(draft -> {
                draft.ets2GamePath=etsPath;
                draft.atsGamePath=atsPath;
                draft.firewallSetupHadErrors=skipFirewall;
            })) warnSettings(owner);

            var report=new StringBuilder();
            boolean failed=false;
            for (var box : java.util.List.of(ets.select,ats.select,lan)) {
                int i=actions.indexOf(box);
                String error=i<0 ? null : errors.get(i);
                report.append(box.getText());
                if (i>=0) report.append(" — ").append(error==null ? tr("готово","done") : error);
                else if (box.isEnabled()) report.append(tr(" — пропущено"," — skipped"));
                report.append('\n');
                if (error!=null) {
                    LOG.warn("{} — {}",box.getText(),error);
                    failed=true;
                } else if (i>=0) {
                    box.setSelected(false);
                    box.setEnabled(false);
                    if (box==lan) lan.setText(tr("Правило настроено","Rule configured")+" · TCP "+config.port());
                    else {
                        var choice=box==ets.select ? ets : ats;
                        choice.setFolder(choice.folder,true);
                    }
                }
            }
            if (!failed) {
                JOptionPane.showMessageDialog(owner,report.toString(),title,JOptionPane.INFORMATION_MESSAGE);
                return;
            }
            var message=new JTextArea(report.toString(),7,44);
            message.setLineWrap(true);
            message.setWrapStyleWord(true);
            message.setEditable(false);
            message.setCaretPosition(0);
            if (JOptionPane.showOptionDialog(owner,new JScrollPane(message),title,JOptionPane.DEFAULT_OPTION,
                    JOptionPane.WARNING_MESSAGE,null,new String[]{tr("Повторить…","Retry…"),tr("Закрыть","Close")},null)!=0) return;
        }
    }

    private void warnSettings(Component owner) {
        JOptionPane.showMessageDialog(owner, tr("Не удалось сохранить настройки. Проверьте состояние установки.",
                "Settings could not be saved. Check installation status."), "ETS2 Dashboard Web", JOptionPane.WARNING_MESSAGE);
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
