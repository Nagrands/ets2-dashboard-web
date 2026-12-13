package ets2painelweb.ui;

import ets2painelweb.config.AppConfig;
import ets2painelweb.config.PersistedSettings;
import ets2painelweb.setup.ReleaseCheck;
import ets2painelweb.setup.WindowsStartup;

import javax.swing.*;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

import static ets2painelweb.Language.tr;
import static ets2painelweb.ui.WindowComponents.*;

final class StartupPreferences {
    private final WindowsStartup startup = WindowsStartup.currentUser();
    private final PersistedSettings settings;
    private final EventLog events;
    private final Consumer<String> open;
    private JCheckBox launch;
    private JLabel startupHint, result;
    private JButton check;
    private boolean checking;
    private ReleaseCheck.Result latest;

    StartupPreferences(PersistedSettings settings, EventLog events, Consumer<String> open) {
        this.settings = settings;
        this.events = events;
        this.open = open;
    }

    void addTo(JPanel page) {
        launch = new JCheckBox(tr("Запускать при входе в Windows", "Launch when I sign in to Windows"));
        launch.setOpaque(false);
        startupHint = new JLabel();
        showStartup(startup.status());
        launch.addActionListener(e -> changeStartup());
        addSection(page, card(tr("Автозапуск", "Startup"), launch, startupHint));

        JCheckBox automatic = new JCheckBox(tr("Проверять обновления при запуске", "Check for updates at startup"),
                settings.checkUpdatesOnStartup);
        automatic.setOpaque(false);
        automatic.addActionListener(e -> {
            boolean previous = settings.checkUpdatesOnStartup;
            settings.checkUpdatesOnStartup = automatic.isSelected();
            if (!settings.trySave()) {
                settings.checkUpdatesOnStartup = previous;
                automatic.setSelected(previous);
                JOptionPane.showMessageDialog(page, tr("Не удалось сохранить настройку.", "Could not save setting."),
                        tr("Обновления", "Updates"), JOptionPane.ERROR_MESSAGE);
            }
        });
        result = new JLabel();
        check = primaryButton(tr("Проверить сейчас", "Check now"), this::checkNow);
        updateResult();
        addSection(page, card(tr("Обновления", "Updates") + " · " + AppConfig.version(), automatic,
                new JLabel(tr("Проверка через GitHub. Установка вручную.", "Checks GitHub. Install updates manually.")),
                result, actions(check, button(tr("Открыть релиз", "Open release"), () -> open.accept(ReleaseCheck.PAGE)))));
    }

    private void showStartup(WindowsStartup.Status status) {
        launch.setSelected(status == WindowsStartup.Status.ON);
        launch.setEnabled(status == WindowsStartup.Status.ON || status == WindowsStartup.Status.OFF
                || status == WindowsStartup.Status.OTHER_PATH);
        startupHint.setText(switch (status) {
            case ON, OFF -> tr("Только для текущего пользователя Windows.", "Only for the current Windows user.");
            case UNAVAILABLE -> tr("Автозапуск доступен в версии EXE для Windows.", "Startup is available in the packaged Windows EXE.");
            case PATH_TOO_LONG -> tr("Слишком длинный путь. Переместите приложение ближе к корню диска.",
                    "Path too long. Move the app closer to the drive root.");
            case OTHER_PATH -> tr("Указана другая копия. Включите, чтобы заменить путь.", "Another copy is registered. Enable to replace its path.");
            case CONFLICT -> tr("Имя записи автозапуска уже занято.", "The startup entry name is already in use.");
            case ERROR -> tr("Не удалось прочитать параметры Windows.", "Could not read Windows settings.");
        });
    }

    private void changeStartup() {
        boolean enabled = launch.isSelected();
        var status = startup.setEnabled(enabled);
        boolean success = status == (enabled ? WindowsStartup.Status.ON : WindowsStartup.Status.OFF);
        showStartup(success ? status : startup.status());
        if (success) {
            events.add(EventLog.Level.INFO, () -> enabled ? tr("Автозапуск включён", "Startup enabled")
                    : tr("Автозапуск отключён", "Startup disabled"));
        } else {
            JOptionPane.showMessageDialog(launch, tr("Не удалось изменить автозапуск.", "Could not change startup."),
                    tr("Автозапуск", "Startup"), JOptionPane.ERROR_MESSAGE);
        }
    }

    void checkNow() {
        if (checking) return;
        checking = true;
        updateResult();
        new SwingWorker<ReleaseCheck.Result, Void>() {
            @Override protected ReleaseCheck.Result doInBackground() throws Exception {
                return ReleaseCheck.latest();
            }

            @Override protected void done() {
                checking = false;
                try {
                    latest = get();
                } catch (ExecutionException | InterruptedException ex) {
                    latest = new ReleaseCheck.Result(ReleaseCheck.Status.FAILED, "");
                }
                updateResult();
                var snapshot = latest;
                events.add(level(snapshot), () -> message(snapshot));
            }
        }.execute();
    }

    private void updateResult() {
        check.setEnabled(!checking);
        result.setText(checking ? tr("Проверка…", "Checking…")
                : latest == null ? tr("Проверка ещё не выполнялась.", "No checks yet.") : message(latest));
        if (checking || latest == null) result.setForeground(UIManager.getColor("Label.foreground"));
        else result.setForeground(switch (level(latest)) {
            case SUCCESS -> successColor();
            case WARNING -> warningColor();
            default -> UIManager.getColor("Label.foreground");
        });
    }

    private static EventLog.Level level(ReleaseCheck.Result release) {
        return switch (release.status()) {
            case AVAILABLE -> EventLog.Level.SUCCESS;
            case CURRENT -> EventLog.Level.INFO;
            case FAILED, UNKNOWN_VERSION -> EventLog.Level.WARNING;
        };
    }

    private static String message(ReleaseCheck.Result release) {
        return switch (release.status()) {
            case AVAILABLE -> tr("Доступна новая версия ", "Update available: ") + release.version();
            case CURRENT -> tr("Новых версий нет.", "No newer version available.");
            case UNKNOWN_VERSION -> tr("Не удалось сравнить версии. Откройте релиз.", "Cannot compare versions. Open the release.");
            case FAILED -> tr("Не удалось проверить обновления. Повторите позже.", "Update check failed. Try again later.");
        };
    }
}
