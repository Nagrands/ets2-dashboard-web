package ets2painelweb.ui;

import static com.formdev.flatlaf.FlatClientProperties.*;
import static ets2painelweb.ui.DesktopShell.*;
import static ets2painelweb.Language.tr;
import static ets2painelweb.ui.WindowComponents.*;

import ets2painelweb.Language;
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

    public MainWindow(AppConfig config, PersistedSettings settings, TelemetryJsonSource telemetry,
                      GameKeyPressService keys, ets2painelweb.web.MapControl maps,
                      java.util.function.Supplier<WebServer.Connections> connections, Runnable onReinstall, Runnable onUninstall, Runnable onExit) {
        super("ETS2 Dashboard Web " + AppConfig.version());
        this.maps = maps;
        this.connections = connections;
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
        events.add(EventLog.Level.SUCCESS, () -> tr("Сервер запущен на порту ", "Server started on port ") + config.port());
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
        addSection(panel, card(tr("Сетевой интерфейс", "Network interface"),
                interfaces, actions(button(tr("Обновить список", "Refresh list"), this::refreshInterfaces)),
                new JLabel(tr("HTTP-порт: ", "HTTP port: ") + config.port()),
                new JLabel(tr("Выбор меняет адрес подключения, а не привязку сервера.",
                        "Selection changes the connection address, not the server binding."))));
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
        activeInterface = n;
        String base = "http://" + n.ip() + ":" + config.port();
        String next = base + "/";
        if (!dashboardUrl.isEmpty() && !dashboardUrl.equals(next))
            events.add(EventLog.Level.INFO, () -> tr("Адрес панели: ", "Dashboard address: ") + next);
        dashboardUrl = next;
        apiUrl = base + WebServer.TELEMETRY_PATH;
        diagnostics.reset(dashboardUrl, n.localOnly());
        online.setText(n.localOnly() ? tr("Только этот ПК", "This PC only") : tr("В сети    │    Локальная сеть", "Online    │    Local network"));
        online.setForeground(n.localOnly() ? warningColor() : successColor());
        overview.connection.updateAddress(n, dashboardUrl);
        catalog.updateAddress(n, dashboardUrl);
        networkUrlField.setText(dashboardUrl);
        apiUrlField.setText(apiUrl);
        if (trayIcon != null) trayIcon.setToolTip("ETS2 Dashboard Web - " + base);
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

    private void setupTray(Image icon) {
        if (!SystemTray.isSupported() || icon == null) return;
        PopupMenu menu = new PopupMenu();
        MenuItem open = new MenuItem(tr("Открыть", "Open"));
        open.addActionListener(e -> SwingUtilities.invokeLater(this::restore));
        MenuItem exit = new MenuItem(tr("Выход", "Exit"));
        exit.addActionListener(e -> SwingUtilities.invokeLater(onExit));
        menu.add(open);
        menu.add(exit);
        Image tray = loadImage("/tray-icon.png");
        trayIcon = new TrayIcon(tray == null ? icon : tray, "ETS2 Dashboard Web", menu);
        trayIcon.setImageAutoSize(true);
        trayIcon.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() >= 2) SwingUtilities.invokeLater(MainWindow.this::restore);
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
