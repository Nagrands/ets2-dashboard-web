package ets2painelweb;

import static ets2painelweb.Language.tr;

import ets2painelweb.broadcast.TelemetryBroadcaster;
import ets2painelweb.config.AppConfig;
import ets2painelweb.config.PersistedSettings;
import ets2painelweb.keys.GameKeyPressService;
import ets2painelweb.keys.KeyActionWhitelist;
import ets2painelweb.keys.WindowsScancodeKeySender;
import ets2painelweb.setup.FirstRunSetup;
import ets2painelweb.telemetry.TelemetryJsonSource;
import ets2painelweb.ui.Ipv4NetworkInterface;
import ets2painelweb.ui.MainWindow;
import ets2painelweb.ui.ThemeManager;
import ets2painelweb.web.WebServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;

public final class App {

    public static final String ARG_UNINSTALL = "-uninstall";
    public static final String ARG_UNINSTALL_PT = "--desinstalar";
    public static final String ARG_CONSOLE_ONLY_NO_WINDOW = "--sem-janela";
    public static final String ARG_SEND_KEYS_TO_ANY_WINDOW = "--qualquer-janela";
    public static final String ARG_PORT_PREFIX = "--porta=";
    public static final String ARG_USE_TEST_TELEMETRY_FILE = "--dados-teste";

    private static Logger log;

    private App() {}

    public static void main(String[] args) throws Exception {
        List<String> arguments = Arrays.asList(args);
        Path programDirectory = AppConfig.detectProgramDirectory();
        System.setProperty("ets2painelweb.logfile", programDirectory.resolve("ets2-dashboard-web.log").toString());
        log = LoggerFactory.getLogger(App.class);
        AppConfig config = loadConfigWithCommandLineOverrides(programDirectory, arguments);
        PersistedSettings settings = PersistedSettings.load(config.settingsFile());
        Language.select(settings.language);
        log.info(tr("Запуск ETS2 Dashboard Web {} в {} (Java {}, {})", "Starting ETS2 Dashboard Web {} in {} (Java {}, {})"), AppConfig.version(), programDirectory,
                System.getProperty("java.version"), System.getProperty("os.name"));

        boolean consoleOnly = arguments.contains(ARG_CONSOLE_ONLY_NO_WINDOW) || java.awt.GraphicsEnvironment.isHeadless();

        if (!consoleOnly) {
            if (!ThemeManager.apply(settings.theme)) ThemeManager.apply(ThemeManager.SYSTEM);
            Language.select(settings.language);
        }

        if (arguments.contains(ARG_UNINSTALL) || arguments.contains(ARG_UNINSTALL_PT)) {
            SwingUtilities.invokeAndWait(() -> new FirstRunSetup(config, settings).uninstallPluginsAndFirewallRule(null));
            System.exit(0);
        }

        if (!consoleOnly) {
            FirstRunSetup setup = new FirstRunSetup(config, settings);
            if (!setup.isComplete()) SwingUtilities.invokeAndWait(() -> setup.installMissing(null, false));
        }

        TelemetryJsonSource telemetry = new TelemetryJsonSource(config);
        KeyActionWhitelist whitelist;
        try {
            whitelist = KeyActionWhitelist.load(config.keysFile());
        } catch (Exception e) {
            log.error(tr("Ошибка keys.json, используются стандартные клавиши", "Invalid keys.json, using default keys"), e);
            whitelist = KeyActionWhitelist.defaults();
        }
        GameKeyPressService keys = new GameKeyPressService(whitelist, new WindowsScancodeKeySender(), config);
        WebServer web = new WebServer(config, telemetry, keys);
        try {
            web.start(config.port());
        } catch (Exception e) {
            log.error(tr("Ошибка открытия порта {}", "Failed to open port {}"), config.port(), e);
            showFatalErrorAndExit(consoleOnly, tr("Не удалось открыть порт ", "Could not open port ") + config.port() + ".\n"
                    + tr("Возможно, порт уже занят другой программой или копией сервера.\n\n", "Is another application or server instance already using this port?\n\n") + e.getMessage());
            return;
        }
        TelemetryBroadcaster broadcaster = new TelemetryBroadcaster(config, telemetry);
        broadcaster.start();

        Runnable shutdown = () -> {
            log.info(tr("Завершение работы", "Shutting down"));
            broadcaster.close();
            web.close();
            telemetry.close();
        };

        if (consoleOnly) {
            keys.addKeyPressLogListener(System.out::println);
            Runtime.getRuntime().addShutdownHook(new Thread(shutdown));
            System.out.println(tr("ETS2 Dashboard Web запущен на порту ", "ETS2 Dashboard Web running on port ") + config.port() + tr(". Для выхода нажмите Ctrl+C.", ". Press Ctrl+C to exit."));
            for (var network : Ipv4NetworkInterface.listActiveLocalNetworkFirst())
                System.out.println("   http://" + network.ip() + ":" + config.port() + "/   (" + network.name() + ")");
            return;
        }

        SwingUtilities.invokeLater(() -> {
            MainWindow[] window = new MainWindow[1];
            FirstRunSetup setup = new FirstRunSetup(config, settings);
            Runnable exit = () -> {
                window[0].removeTrayIcon();
                window[0].dispose();
                shutdown.run();
                System.exit(0);
            };
            window[0] = new MainWindow(config, settings, telemetry, keys,
                    () -> setup.installMissing(window[0], true),
                    () -> {
                        int answer = JOptionPane.showConfirmDialog(window[0],
                                tr("Удалить плагин телеметрии из игр и правило брандмауэра?", "Remove the telemetry plugin from the games and delete the firewall rule?"),
                                tr("Удаление", "Uninstall"), JOptionPane.YES_NO_OPTION);
                        if (answer == JOptionPane.YES_OPTION) setup.uninstallPluginsAndFirewallRule(window[0]);
                    },
                    exit);
            window[0].setVisible(true);
        });
    }

    private static AppConfig loadConfigWithCommandLineOverrides(Path programDirectory, List<String> arguments) throws Exception {
        AppConfig fromFile = AppConfig.loadFromProgramDirectory(programDirectory);
        String port = arguments.stream().filter(s -> s.startsWith(ARG_PORT_PREFIX))
                .map(s -> s.substring(ARG_PORT_PREFIX.length())).findFirst().orElse(null);
        boolean anyWindow = arguments.contains(ARG_SEND_KEYS_TO_ANY_WINDOW);
        boolean testData = arguments.contains(ARG_USE_TEST_TELEMETRY_FILE);
        if (port == null && !anyWindow && !testData) return fromFile;

        Properties properties = new Properties();
        try (var reader = Files.newBufferedReader(AppConfig.propertiesFile(programDirectory))) {
            properties.load(reader);
        } catch (Exception ignored) {
        }
        if (port != null) properties.setProperty("Port", port);
        if (anyWindow) properties.setProperty("KeysAnyWindow", "true");
        if (testData) properties.setProperty("UseTestTelemetry", "true");
        return AppConfig.fromProperties(programDirectory, properties);
    }

    private static void showFatalErrorAndExit(boolean consoleOnly, String message) {
        if (consoleOnly) {
            System.err.println(message);
        } else {
            JOptionPane.showMessageDialog(null, message, "ETS2 Dashboard Web", JOptionPane.ERROR_MESSAGE);
        }
        System.exit(1);
    }
}
