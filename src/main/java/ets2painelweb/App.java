package ets2painelweb;

import static ets2painelweb.Language.tr;

import ets2painelweb.runtime.ApplicationRuntime;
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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.*;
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
        boolean commandPort = arguments.stream().anyMatch(a -> a.startsWith(ARG_PORT_PREFIX));
        if (!commandPort && settings.tcpPort != null) config.setPort(settings.tcpPort);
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
        var runtime = new ApplicationRuntime(config, keys, telemetry, () -> settings.telemetryHz);
        String startupError = null;
        try {
            runtime.start(settings.bindIp, config.port(), settings.ets2GamePath, settings.routeMapPath);
        } catch (RuntimeException e) {
            startupError = tr("Не удалось запустить сервер", "Server startup failed") + " · TCP " + config.port() + " · " + e.getMessage();
            log.error(startupError, e);
            if (consoleOnly) {
                runtime.close();
                showFatalErrorAndExit(true, startupError);
                return;
            }
        }
        final String failure = startupError;
        Runtime.getRuntime().addShutdownHook(new Thread(runtime::close, "shutdown"));

        if (consoleOnly) {
            keys.addKeyPressLogListener(System.out::println);
            System.out.println(tr("ETS2 Dashboard Web запущен на порту ", "ETS2 Dashboard Web running on port ") + config.port() + tr(". Для выхода нажмите Ctrl+C.", ". Press Ctrl+C to exit."));
            for (var network : Ipv4NetworkInterface.listActiveLocalNetworkFirst())
                if (settings.bindIp.isEmpty() || settings.bindIp.equals(network.ip()))
                    System.out.println("   http://" + network.ip() + ":" + config.port() + "/   (" + network.name() + ")");
            return;
        }

        launchWindow(runtime, () -> {
            MainWindow[] window = new MainWindow[1];
            Runnable exit = () -> {
                window[0].removeTrayIcon();
                window[0].dispose();
                Thread.ofPlatform().name("stop-server").start(() -> {
                    try { runtime.close(); }
                    finally { System.exit(0); }
                });
            };
            window[0] = new MainWindow(config, settings, telemetry, keys, runtime, commandPort, failure,
                    () -> new FirstRunSetup(config, settings).installMissing(window[0], true),
                    () -> {
                        int answer = JOptionPane.showConfirmDialog(window[0],
                                tr("Удалить плагин телеметрии из игр и правило брандмауэра?", "Remove the telemetry plugin from the games and delete the firewall rule?"),
                                tr("Удаление", "Uninstall"), JOptionPane.YES_NO_OPTION);
                        if (answer == JOptionPane.YES_OPTION) new FirstRunSetup(config, settings).uninstallPluginsAndFirewallRule(window[0]);
                    },
                    exit);
            window[0].setVisible(true);
            SwingUtilities.invokeLater(window[0]::offerDesktopShortcut);
        });
    }

    private static void launchWindow(ApplicationRuntime runtime, Runnable create) throws Exception {
        try {
            SwingUtilities.invokeAndWait(create);
        } catch (Exception e) {
            runtime.close();
            throw e;
        }
    }

    static AppConfig loadConfigWithCommandLineOverrides(Path programDirectory, List<String> arguments) throws Exception {
        String port = arguments.stream().filter(s -> s.startsWith(ARG_PORT_PREFIX))
                .map(s -> s.substring(ARG_PORT_PREFIX.length())).findFirst().orElse(null);
        boolean anyWindow = arguments.contains(ARG_SEND_KEYS_TO_ANY_WINDOW);
        boolean testData = arguments.contains(ARG_USE_TEST_TELEMETRY_FILE);
        Properties properties = new Properties();
        if (port != null) properties.setProperty("Port", port);
        if (anyWindow) properties.setProperty("KeysAnyWindow", "true");
        if (testData) properties.setProperty("UseTestTelemetry", "true");
        return AppConfig.loadFromProgramDirectory(programDirectory, properties);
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
