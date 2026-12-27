package ets2painelweb.ui;

import static com.formdev.flatlaf.FlatClientProperties.*;
import static ets2painelweb.ui.DesktopShell.*;
import static ets2painelweb.Language.tr;
import static ets2painelweb.ui.WindowComponents.*;

import ets2painelweb.Language;
import ets2painelweb.runtime.ApplicationRuntime;
import ets2painelweb.config.AppConfig;
import ets2painelweb.config.PersistedSettings;
import ets2painelweb.keys.GameKeyPressService;
import ets2painelweb.setup.DesktopShortcut;
import ets2painelweb.setup.GamePlugins;
import ets2painelweb.setup.PluginInstaller.Game;
import ets2painelweb.telemetry.RunningGameDetector;
import ets2painelweb.telemetry.TelemetryJsonSource;
import ets2painelweb.web.WebServer;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.List;

public final class MainWindow extends JFrame {
    private static final long serialVersionUID = 1L;
    private static final Dimension MINIMUM_SIZE = new Dimension(800, 560);
    private static final Dimension INITIAL_SIZE = new Dimension(820, 690);

    private final AppConfig config;
    private final PersistedSettings settings;
    private final TelemetryJsonSource telemetry;
    private final Runnable onReinstall;
    private final Runnable onUninstall;
    private final Runnable onExit;
    private final KeyEditor keyEditor;
    private final StartupPreferences startup;
    private JButton shortcutButton;
    private boolean creatingShortcut;

    private final JComboBox<Ipv4NetworkInterface> interfaces = new JComboBox<>();
    private final EventLog events = new EventLog(this::eventsChanged);
    private final LogPanel logs = new LogPanel(events);
    private TelemetryJsonSource.Status lastStatus;
    private final Timer statusTimer;

    private JLabel online;
    private JTextField networkUrlField, apiUrlField;
    private OverviewPanel overview;
    private final java.util.function.Supplier<WebServer.Connections> connections;
    private ets2painelweb.catalog.PanelHealth health;
    private final PreviewCache previewCache = new PreviewCache();
    private DashboardCatalog catalog;
    private NetworkDiagnostics diagnostics;
    private final ets2painelweb.web.MapControl maps;
    private MapsPanel mapsPanel;
    private PluginPanel ets2Plugin, atsPlugin;
    private JPanel pages;
    private Page currentPage = Page.OVERVIEW;
    private String dashboardUrl = "", apiUrl = "";
    private boolean refreshingInterfaces;
    private TrayIcon trayIcon;
    private boolean trayHintShown;

    private final ApplicationRuntime runtime;
    private NetworkEditor editor;
    private boolean changing, commandPort;
    private TrayMenu popup;

    public MainWindow(AppConfig config, PersistedSettings settings, TelemetryJsonSource telemetry,
                      GameKeyPressService keys, ApplicationRuntime runtime, boolean commandPort, String failure,
                      Runnable onReinstall, Runnable onUninstall, Runnable onExit) {
        super("ETS2 Dashboard Web " + AppConfig.version());
        this.runtime = runtime;
        this.commandPort = commandPort;
        this.maps = runtime.maps();
        this.connections = runtime::connections;
        this.config = config;
        this.settings = settings;
        this.telemetry = telemetry;
        this.onReinstall = () -> runSetup(onReinstall);
        this.onUninstall = () -> runSetup(onUninstall);
        startup = new StartupPreferences(settings, events, this::open);
        keyEditor = new KeyEditor(keys, config.keysFile());
        this.onExit = () -> {
            if (keyEditor.canClose()) onExit.run();
        };

        Image icon = loadIcon();
        if (icon != null) setIconImage(icon);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { MainWindow.this.onExit.run(); }
            @Override public void windowOpened(WindowEvent e) { showUpdate(); }
            @Override public void windowDeiconified(WindowEvent e) { showUpdate(); }
            @Override public void windowIconified(WindowEvent e) { minimizeToTray(); }
        });

        interfaces.addActionListener(e -> {
            if (!refreshingInterfaces) selectInterface();
        });
        rebuild();
        setMinimumSize(MINIMUM_SIZE);
        setSize(INITIAL_SIZE);
        setLocationRelativeTo(null);

        keys.addKeyEventListener(event -> SwingUtilities.invokeLater(() -> events.addKey(event)));
        refreshInterfaces();
        setupTray(icon);
        statusTimer = new Timer(1000, e -> updateStatus());
        statusTimer.start();
        java.util.concurrent.CompletableFuture.supplyAsync(() -> ets2painelweb.catalog.PanelHealth.scan(config.htmlDir()))
                .whenCompleteAsync((result, error) -> {
                    if (disposed) return;
                    health = error == null ? result : ets2painelweb.catalog.PanelHealth.failed();
                    overview.health(health);
                    for (var problem : health.problems()) events.add(EventLog.Level.ERROR, problem::message);
                    if (health.problems().isEmpty()) events.add(EventLog.Level.SUCCESS,
                            () -> tr("Проверка файлов панелей завершена", "Dashboard files checked"));
                }, SwingUtilities::invokeLater);
        updateStatus();
        if (failure != null) recovery(failure);
        else reportStart();
        startup.checkOnStartup(this::showUpdate);
        if (config.keysAnyWindow())
            events.add(EventLog.Level.WARNING, () -> tr("Внимание: KeysAnyWindow=true. Клавиши отправляются в ЛЮБОЕ активное окно.",
                    "Warning: KeysAnyWindow=true sends keys to ANY active window."));
    }

    private void rebuild() {
        boolean integrated = UIManager.getLookAndFeel() instanceof com.formdev.flatlaf.FlatLaf
                && com.formdev.flatlaf.ui.FlatNativeWindowBorder.isSupported();
        getRootPane().putClientProperty(FULL_WINDOW_CONTENT, integrated);
        getRootPane().putClientProperty(TITLE_BAR_HEIGHT, integrated ? 54 : null);
        online = label(" ", 14, false);
        pages = new JPanel(new CardLayout());
        overview = new OverviewPanel(() -> open(dashboardUrl), () -> copy(dashboardUrl), config.keysAnyWindow());
        overview.openLog.addActionListener(e -> showPage(Page.LOGS));
        if (health != null) overview.health(health);
        pages.add(scrollPage(overview.page), Page.OVERVIEW.name());
        if (catalog != null) catalog.dispose();
        catalog = new DashboardCatalog(config.htmlDir(), settings, this::open, this::copy, previewCache);
        pages.add(catalog.scrollPane(), Page.PANELS.name());
        mapsPanel = new MapsPanel(maps, settings, this::openFile);
        pages.add(scrollPage(mapsPanel.page), Page.MAPS.name());
        pages.add(scrollPage(network()), Page.NETWORK.name());
        pages.add(scrollPage(keyEditor.build()), Page.KEYS.name());
        pages.add(scrollPage(plugins()), Page.PLUGINS.name());
        pages.add(logs.build(this::copy, this::openFolder), Page.LOGS.name());
        pages.add(scrollPage(preferences()), Page.SETTINGS.name());
        JPanel content = new JPanel(new BorderLayout());
        content.add(startup.banner(), BorderLayout.NORTH);
        content.add(pages, BorderLayout.CENTER);
        setContentPane(DesktopShell.build(getIconImage(), menu(), content, online, config.port(), currentPage, this::showPage));
        showPage(currentPage);
        onInterfaceChanged();
        updateStatus();
        overview.updateEvents(events);
        revalidate();
        repaint();
    }

    private void showPage(Page page) {
        currentPage = page;
        ((JComponent) getContentPane()).putClientProperty("currentPage", page);
        if (page == Page.MAPS) mapsPanel.refresh();
        if (page == Page.PLUGINS) refreshPlugins();
        ((CardLayout) pages.getLayout()).show(pages, page.name());
    }

    private JPanel network() {
        JPanel panel = page(pageName(Page.NETWORK), tr("Адреса сервера и сетевой интерфейс для подключения.",
                "Server addresses and the network interface used for connection."));
        networkUrlField = readOnlyField();
        apiUrlField = readOnlyField();
        editor = new NetworkEditor(interfaces, () -> applyNetwork(false), this::resetNetwork, this::refreshInterfaces);
        resetNetwork();
        editor.busy(changing);
        addSection(panel, editor.panel(commandPort));
        diagnostics = new NetworkDiagnostics(config.port(), events);
        pair(panel, 740, card(tr("Адрес приборной панели", "Dashboard URL"), networkUrlField,
                actions(primaryButton(tr("Открыть", "Open"), () -> open(dashboardUrl)),
                        button(tr("Копировать", "Copy"), () -> copy(dashboardUrl)))),
                card(tr("API телеметрии (JSON)", "Telemetry API (JSON)"), apiUrlField,
                actions(button(tr("Открыть JSON", "Open JSON"), () -> open(apiUrl)),
                        button(tr("Копировать", "Copy"), () -> copy(apiUrl)))));
        addSection(panel, diagnostics.panel());
        return panel;
    }

    private void runSetup(Runnable action) {
        action.run();
        refreshPlugins();
        onInterfaceChanged();
    }

    private void refreshPlugins() {
        ets2Plugin.refresh();
        atsPlugin.refresh();
    }

    private JPanel plugins() {
        JPanel panel = page(pageName(Page.PLUGINS), tr("Закройте игру перед установкой или удалением плагина.",
                "Close the game before installing or removing the plugin."));
        GamePlugins plugins = new GamePlugins(config.pluginDll(), settings);
        ets2Plugin = new PluginPanel(plugins, Game.ETS2, events);
        atsPlugin = new PluginPanel(plugins, Game.ATS, events);
        pair(panel, 1050, ets2Plugin.panel(), atsPlugin.panel());

        addSection(panel, card(tr("Обе игры и брандмауэр", "Both games and firewall"),
                actions(button(tr("Проверить снова", "Check again"), this::refreshPlugins)),
                actions(button(tr("Мастер установки…", "Setup wizard…"), onReinstall),
                        button(tr("Удалить плагины и правило…", "Remove plugins and rule…"), onUninstall))));
        return panel;
    }

    private JPanel preferences() {
        JPanel panel = page(pageName(Page.SETTINGS), tr("Внешний вид и параметры приложения.", "Appearance and application preferences."));
        ButtonGroup themes = new ButtonGroup();
        JPanel themeChoices = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 0));
        themeChoices.setOpaque(false);
        for (String theme : List.of(ThemeManager.DARK, ThemeManager.LIGHT, ThemeManager.SYSTEM)) {
            String title = switch (theme) {
                case ThemeManager.LIGHT -> tr("Светлая", "Light");
                case ThemeManager.SYSTEM -> tr("Системная", "System");
                default -> tr("Тёмная", "Dark");
            };
            JRadioButton choice = new JRadioButton(title, theme.equals(ThemeManager.normalize(settings.theme)));
            choice.setOpaque(false);
            choice.addActionListener(e -> changeTheme(theme));
            themes.add(choice);
            themeChoices.add(choice);
        }
        ButtonGroup languages = new ButtonGroup();
        JPanel languageChoices = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 0));
        languageChoices.setOpaque(false);
        for (String language : List.of("ru", "en")) {
            JRadioButton choice = new JRadioButton(language.equals("ru") ? "Русский" : "English",
                    language.equals("en") == "en".equals(settings.language));
            choice.setOpaque(false);
            choice.addActionListener(e -> changeLanguage(language));
            languages.add(choice);
            languageChoices.add(choice);
        }
        pair(panel, 890, card(tr("Оформление", "Appearance"), themeChoices,
                new JLabel(tr("Системная тема использует стандартное оформление ОС.",
                        "System uses the operating system's native look and feel."))),
                card(tr("Язык окна Windows", "Windows app language"), languageChoices));
        int[] rates = {20, 30, 60};
        JComboBox<String> performance = new JComboBox<>(new String[]{
                tr("Экономичный · 20 Гц", "Economy · 20 Hz"),
                tr("Сбалансированный · 30 Гц", "Balanced · 30 Hz"),
                tr("Максимальный · 60 Гц", "Maximum · 60 Hz")
        });
        performance.setSelectedIndex(java.util.Arrays.binarySearch(rates, settings.telemetryHz));
        performance.addActionListener(event -> {
            int hz = rates[performance.getSelectedIndex()];
            if (hz != settings.telemetryHz && !savePreference(draft -> draft.telemetryHz = hz))
                performance.setSelectedIndex(java.util.Arrays.binarySearch(rates, settings.telemetryHz));
        });
        addSection(panel, card(tr("Производительность", "Performance"), performance,
                new JLabel(tr("Браузер может снизить частоту для своего устройства.",
                        "Each browser can set a lower refresh rate."))));

        shortcutButton = button(tr("Создать ярлык", "Create shortcut"), this::createDesktopShortcut);
        shortcutButton.setVisible(DesktopShortcut.available());
        shortcutButton.setEnabled(!creatingShortcut);
        addSection(panel, card(tr("Приложение", "Application"),
                actions(button(tr("Папка приложения", "Application folder"), this::openFolder),
                        button(tr("Руководство", "User guide"), this::openGuide), shortcutButton)));
        startup.addTo(panel);
        return panel;
    }

    private JMenuBar menu() {
        JMenuBar bar = new JMenuBar();
        JMenu server = new JMenu(tr("Сервер", "Server"));
        server.add(item(tr("Открыть панель в браузере", "Open dashboard in browser"), () -> open(dashboardUrl)));
        server.add(item(tr("Открыть папку приложения", "Open application folder"), this::openFolder));
        server.addSeparator();
        server.add(item(tr("Мастер установки…", "Setup wizard…"), onReinstall));
        server.add(item(tr("Удалить плагин и правило брандмауэра…", "Remove plugin and firewall rule…"), onUninstall));
        server.addSeparator();
        server.add(item(tr("Выход", "Exit"), onExit));
        JMenu languages = new JMenu(tr("Язык", "Language"));
        languages.add(item("Русский", () -> changeLanguage("ru")));
        languages.add(item("English", () -> changeLanguage("en")));
        JMenu help = new JMenu(tr("Справка", "Help"));
        help.add(item(tr("Руководство", "User guide"), this::openGuide));
        help.add(item(tr("Данные телеметрии (JSON)", "Telemetry data (JSON)"), () -> open(apiUrl)));
        JMenu more = new JMenu("•••");
        more.setToolTipText(tr("Меню", "Menu"));
        more.getAccessibleContext().setAccessibleName(more.getToolTipText());
        more.add(server);
        more.add(languages);
        more.add(help);
        bar.add(more);
        bar.setBorder(BorderFactory.createEmptyBorder());
        return bar;
    }

    private void changeLanguage(String language) {
        if (language.equals(settings.language)) return;
        if (!savePreference(draft -> draft.language = language)) {
            rebuild();
            return;
        }
        Language.select(language);
        removeTrayIcon();
        rebuild();
        interfaces.repaint();
        setupTray(getIconImage());
    }

    private void changeTheme(String theme) {
        if (theme.equals(ThemeManager.normalize(settings.theme))) return;
        if (!ThemeManager.apply(theme)) {
            JOptionPane.showMessageDialog(this, tr("Не удалось применить тему.", "Could not apply theme."),
                    getTitle(), JOptionPane.WARNING_MESSAGE);
            rebuild();
            return;
        }
        if (!savePreference(draft -> draft.theme = theme)) ThemeManager.apply(settings.theme);
        Language.select(settings.language);
        SwingUtilities.updateComponentTreeUI(this);
        rebuild();
    }

    private void refreshInterfaces() {
        List<Ipv4NetworkInterface> list = Ipv4NetworkInterface.listActiveLocalNetworkFirst();
        Ipv4NetworkInterface chosen = list.stream().filter(n -> n.id().equals(settings.defaultNetworkInterface))
                .findFirst().orElse(list.get(0));
        refreshingInterfaces = true;
        try {
            interfaces.setModel(new DefaultComboBoxModel<>(list.toArray(Ipv4NetworkInterface[]::new)));
            interfaces.setSelectedItem(chosen);
        } finally {
            refreshingInterfaces = false;
        }
        editor.reload(list);
        onInterfaceChanged();
    }

    private boolean savePreference(java.util.function.Consumer<PersistedSettings> change) {
        if (settings.update(change)) return true;
        JOptionPane.showMessageDialog(this, tr("Не удалось сохранить настройку. Изменение отменено.",
                "Could not save setting. Change reverted."), getTitle(), JOptionPane.WARNING_MESSAGE);
        return false;
    }

    private Ipv4NetworkInterface activeInterface;

    private void selectInterface() {
        var chosen = (Ipv4NetworkInterface) interfaces.getSelectedItem();
        if (chosen == null) return;
        if (!chosen.id().equals(settings.defaultNetworkInterface)
                && !savePreference(draft -> draft.defaultNetworkInterface = chosen.id())) {
            refreshingInterfaces = true;
            try { interfaces.setSelectedItem(activeInterface); }
            finally { refreshingInterfaces = false; }
            return;
        }
        onInterfaceChanged();
    }

    private void onInterfaceChanged() {
        Ipv4NetworkInterface n = (Ipv4NetworkInterface) interfaces.getSelectedItem();
        if (n == null) return;
        editor.update();
        if (!settings.bindIp.isEmpty()) {
            String host = settings.bindIp;
            n = Ipv4NetworkInterface.listActiveLocalNetworkFirst().stream().filter(i -> i.ip().equals(host))
                    .findFirst().orElse(new Ipv4NetworkInterface("", host, host));
        }
        activeInterface = n;
        String base = "http://" + n.ip() + ":" + config.port();
        String next = ready() ? base + "/" : "";
        if (!next.isEmpty() && !dashboardUrl.isEmpty() && !dashboardUrl.equals(next))
            events.add(EventLog.Level.INFO, () -> tr("Адрес панели: ", "Dashboard address: ") + next);
        dashboardUrl = next;
        apiUrl = next.isEmpty() ? "" : base + WebServer.TELEMETRY_PATH;
        diagnostics.reset(dashboardUrl, n.localOnly(), config.port());
        online.setText(n.localOnly() ? tr("Только этот ПК", "This PC only") : tr("В сети    │    Локальная сеть", "Online    │    Local network"));
        online.setForeground(n.localOnly() ? warningColor() : successColor());
        if (next.isEmpty()) {
            online.setText(serverState());
            online.setForeground(warningColor());
        }
        ((JComponent) getContentPane()).putClientProperty("tcpPort", config.port());
        overview.connection.updateAddress(n, dashboardUrl);
        catalog.updateAddress(n, dashboardUrl);
        networkUrlField.setText(dashboardUrl);
        apiUrlField.setText(apiUrl);
        if (trayIcon != null) trayIcon.setToolTip("ETS2 Dashboard Web - " + (next.isEmpty() ? serverState() : base));
    }

    private boolean readingStatus;
    private boolean disposed;

    private void updateStatus() {
        if (currentPage == Page.MAPS || currentPage == Page.OVERVIEW) {
            mapsPanel.refresh();
            mapsPanel.updateOverview(overview);
            overview.connection.updateCounts(connections.get());
        }
        if (readingStatus || disposed) return;
        readingStatus = true;
        java.util.concurrent.CompletableFuture.supplyAsync(telemetry::status)
                .whenCompleteAsync((status, error) -> {
                    readingStatus = false;
                    if (disposed) return;
                    if (error == null) showStatus(status);
                    else org.slf4j.LoggerFactory.getLogger(MainWindow.class).warn("Telemetry status", error);
                }, SwingUtilities::invokeLater);
    }

    private void showStatus(TelemetryJsonSource.Status status) {
        if (lastStatus != null && lastStatus != status) {
            switch (status) {
                case CONNECTED -> events.add(EventLog.Level.SUCCESS, () -> tr("Телеметрия подключена", "Telemetry connected"));
                case GAME_RUNNING -> events.add(EventLog.Level.WARNING, () -> tr("Ожидание плагина", "Waiting for plugin"));
                case GAME_NOT_RUNNING -> events.add(EventLog.Level.INFO, () -> tr("Игра закрыта", "Game closed"));
                case TEST_FILE -> events.add(EventLog.Level.INFO, () -> tr("Тестовая телеметрия", "Test telemetry"));
            }
        }
        lastStatus = status;
        overview.updateStatus(status, RunningGameDetector.lastSeenGameShortNameOrNull());
    }

    private void copy(String text) {
        if (text.isEmpty()) return;
        try {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
        } catch (RuntimeException ex) {
            JOptionPane.showMessageDialog(this, tr("Не удалось скопировать текст.", "Could not copy text."),
                    getTitle(), JOptionPane.WARNING_MESSAGE);
        }
    }

    private void eventsChanged() {
        logs.refresh();
        overview.updateEvents(events);
    }

    private void showUpdate() {
        if (disposed) return;
        boolean visible = isShowing() && (getExtendedState() & ICONIFIED) == 0;
        startup.showPending(visible, trayIcon == null ? null :
                text -> trayIcon.displayMessage("ETS2 Dashboard Web", text, TrayIcon.MessageType.INFO));
    }

    private boolean ready() { return !changing && runtime.running(); }

    private String serverState() {
        if (changing) return tr("Перезапуск…", "Restarting…");
        return runtime.running() ? tr("Сервер запущен", "Server running") : tr("Сервер остановлен", "Server stopped");
    }

    private void navigate(Page page) {
        restore();
        showPage(page);
    }

    private void showTrayMenu() {
        if (disposed || trayIcon == null) return;
        if (popup != null && popup.isVisible()) { popup.dispose(); return; }
        popup = new TrayMenu(serverState(), dashboardUrl.replace("http://", "").replace("/", ""), ready());
        popup.action(tr("Открыть приложение", "Open application"), DashboardIcon.OVERVIEW, true, this::restore);
        popup.action(tr("Открыть панель в браузере", "Open dashboard in browser"), DashboardIcon.OPEN, ready(), () -> open(dashboardUrl));
        popup.action(tr("Копировать адрес", "Copy address"), DashboardIcon.COPY, ready(), () -> copy(dashboardUrl));
        popup.separator();
        popup.action(tr("Перезапустить сервер", "Restart server"), DashboardIcon.RESTART, ready(), () -> applyNetwork(true));
        popup.action(tr("Настройки сети", "Network settings"), DashboardIcon.NETWORK, true, () -> navigate(Page.NETWORK));
        popup.action(tr("Журнал событий", "Event log"), DashboardIcon.LOGS, true, () -> navigate(Page.LOGS));
        popup.separator();
        popup.action(tr("Настройки", "Settings"), DashboardIcon.SETTINGS, true, () -> navigate(Page.SETTINGS));
        popup.action(tr("Выход", "Exit"), DashboardIcon.EXIT, true, onExit);
        popup.display();
    }

    private void resetNetwork() {
        editor.reset(settings.bindIp, config.port(), Ipv4NetworkInterface.listActiveLocalNetworkFirst());
    }

    private void reportStart() {
        int port = config.port();
        events.add(EventLog.Level.SUCCESS, () -> tr("Сервер запущен на порту ", "Server started on port ") + port);
    }

    private void recovery(String error) {
        showPage(Page.NETWORK);
        events.add(EventLog.Level.ERROR, () -> error);
        boolean missing = !settings.bindIp.isEmpty() && Ipv4NetworkInterface.listActiveLocalNetworkFirst()
                .stream().noneMatch(n -> n.ip().equals(settings.bindIp));
        editor.message.setText(missing ? tr("IP недоступен. Выберите другой адрес.", "IP unavailable. Select another address.")
                : tr("Не удалось открыть TCP ", "Could not open TCP ") + config.port()
                + tr(". Проверьте порт и нажмите «Применить».", ". Check the port and click Apply."));
        editor.message.setToolTipText(error);
        if (!missing) {
            try (var socket = new java.net.ServerSocket(0, 1, java.net.InetAddress.getLoopbackAddress())) {
                editor.port.setText(String.valueOf(socket.getLocalPort()));
            } catch (IOException ignored) { /* allow manual input */ }
        }
    }

    private void applyNetwork(boolean restart) {
        if (changing || disposed) return;
        String host = restart ? settings.bindIp : editor.host();
        int port = restart ? config.port() : NetworkEditor.parsePort(editor.port.getText().strip());
        if (port < 1) {
            editor.message.setText(tr("Введите TCP-порт от 1 до 65535.", "Enter a TCP port from 1 to 65535."));
            return;
        }
        if ((!host.isEmpty() || (!restart && editor.mode.getSelectedIndex() == 1))
                && Ipv4NetworkInterface.listActiveLocalNetworkFirst().stream().noneMatch(n -> n.ip().equals(host))) {
            editor.message.setText(tr("Выберите локальный IPv4.", "Select a local IPv4 address."));
            if (restart) navigate(Page.NETWORK);
            return;
        }
        boolean newPort = port != config.port();
        boolean save = newPort || !settings.bindIp.equals(host);
        if (!restart && !save && ready()) { resetNetwork(); return; }
        changing = true;
        editor.busy(true);
        editor.message.setText(serverState());
        onInterfaceChanged();
        java.util.concurrent.CompletableFuture.runAsync(() -> runtime.rebind(host, port, () ->
                !save || settings.update(draft -> {
                    draft.bindIp = host;
                    if (newPort) draft.tcpPort = port;
                }))).whenCompleteAsync((result, error) -> {
            if (disposed) return;
            changing = false;
            if (popup != null) popup.dispose();
            editor.busy(false);
            if (error == null) {
                editor.message.setToolTipText(null);
                if (newPort && commandPort) { commandPort = false; rebuild(); }
                if (!restart) resetNetwork();
                editor.message.setText(serverState());
                reportStart();
            } else {
                refreshInterfaces();
                restore();
                String reason = String.valueOf(error.getCause());
                if (!runtime.running()) recovery(reason);
                else {
                    events.add(EventLog.Level.ERROR, () -> reason);
                    showPage(Page.NETWORK);
                    editor.message.setText(tr("Не удалось применить. Прежние настройки восстановлены.",
                            "Apply failed. Previous settings restored."));
                }
                JOptionPane.showMessageDialog(this, reason, serverState(), JOptionPane.ERROR_MESSAGE);
                return;
            }
            refreshInterfaces();
        }, SwingUtilities::invokeLater);
    }

    private void setupTray(Image icon) {
        if (!SystemTray.isSupported() || icon == null) return;
        Image tray = loadImage("/tray-icon.png");
        trayIcon = new TrayIcon(tray == null ? icon : tray, "ETS2 Dashboard Web");
        trayIcon.setImageAutoSize(true);
        trayIcon.addMouseListener(new MouseAdapter() {
            @Override public void mouseReleased(MouseEvent e) {
                if (SwingUtilities.isRightMouseButton(e)) SwingUtilities.invokeLater(MainWindow.this::showTrayMenu);
            }
            @Override public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e) && e.getClickCount() >= 2) SwingUtilities.invokeLater(MainWindow.this::restore);
            }
        });
        try {
            SystemTray.getSystemTray().add(trayIcon);
        } catch (AWTException e) {
            trayIcon = null;
        }
        onInterfaceChanged();
    }

    private void minimizeToTray() {
        if (trayIcon == null) return;
        setVisible(false);
        if (!trayHintShown) {
            trayIcon.displayMessage("ETS2 Dashboard Web", tr("Приложение работает в фоне. Дважды щёлкните, чтобы открыть окно.",
                    "Still running. Double-click to open."), TrayIcon.MessageType.INFO);
            trayHintShown = true;
        }
    }

    private void restore() {
        setVisible(true);
        setExtendedState(NORMAL);
        toFront();
    }

    public void removeTrayIcon() {
        if (popup != null) popup.dispose();
        if (trayIcon != null) SystemTray.getSystemTray().remove(trayIcon);
        trayIcon = null;
    }

    @Override public void dispose() {
        disposed = true;
        if (catalog != null) catalog.dispose();
        if (statusTimer != null) statusTimer.stop();
        removeTrayIcon();
        super.dispose();
    }

    private static JMenuItem item(String text, Runnable action) {
        JMenuItem i = new JMenuItem(text);
        i.addActionListener(e -> action.run());
        return i;
    }

    private void open(String url) {
        if (url.isEmpty()) return;
        try {
            if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.BROWSE))
                throw new IOException("Desktop browser unavailable");
            Desktop.getDesktop().browse(URI.create(url));
        } catch (IOException | RuntimeException e) {
            showOpenError(e);
        }
    }

    private void openGuide() {
        openFile(config.home().resolve(tr("README.md", "README.en.md")).toFile());
    }

    public void offerDesktopShortcut() {
        if (isShowing() && DesktopShortcut.acceptOffer(() -> JOptionPane.showConfirmDialog(this,
                tr("Создать ярлык ETS2 Dashboard Web на рабочем столе?",
                        "Create an ETS2 Dashboard Web shortcut on your desktop?"),
                getTitle(), JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION)) {
            createDesktopShortcut();
        }
    }

    private void createDesktopShortcut() {
        if (creatingShortcut) return;
        creatingShortcut = true;
        shortcutButton.setEnabled(false);
        java.util.concurrent.CompletableFuture.supplyAsync(DesktopShortcut::create).thenAcceptAsync(result -> {
            creatingShortcut = false;
            shortcutButton.setEnabled(true);
            if (!isDisplayable()) return;
            boolean warning = result == DesktopShortcut.Result.CONFLICT || result == DesktopShortcut.Result.FAILED;
            JOptionPane.showMessageDialog(this, shortcutMessage(result), getTitle(),
                    warning ? JOptionPane.WARNING_MESSAGE : JOptionPane.INFORMATION_MESSAGE);
        }, SwingUtilities::invokeLater);
    }

    static String shortcutMessage(DesktopShortcut.Result result) {
        return switch (result) {
            case CREATED -> tr("Ярлык создан на рабочем столе.", "Desktop shortcut created.");
            case UPDATED -> tr("Путь в ярлыке обновлён.", "Desktop shortcut path updated.");
            case CURRENT -> tr("Ярлык уже ведёт к этому приложению.", "The shortcut already points to this app.");
            case CONFLICT -> tr("На рабочем столе уже есть другой ярлык с таким именем. Он сохранён без изменений.",
                    "Another shortcut with this name exists on the desktop. It was left unchanged.");
            case FAILED -> tr("Не удалось создать ярлык. Проверьте путь к EXE и доступ к рабочему столу.",
                    "Could not create the shortcut. Check the EXE path and desktop permissions.");
        };
    }

    private void openFolder() {
        openFile(config.home().toFile());
    }

    private void openFile(java.io.File file) {
        try {
            if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.OPEN))
                throw new IOException("Desktop file opening unavailable");
            Desktop.getDesktop().open(file);
        } catch (IOException | RuntimeException e) {
            showOpenError(e);
        }
    }

    private void showOpenError(Exception e) {
        JOptionPane.showMessageDialog(this, tr("Не удалось открыть: ", "Could not open: ") + e.getMessage(),
                getTitle(), JOptionPane.WARNING_MESSAGE);
    }

    static Image loadIcon() {
        return loadImage("/app-icon.png");
    }

    private static Image loadImage(String path) {
        try (InputStream in = MainWindow.class.getResourceAsStream(path)) {
            return in == null ? null : ImageIO.read(in);
        } catch (IOException e) {
            return null;
        }
    }
}
