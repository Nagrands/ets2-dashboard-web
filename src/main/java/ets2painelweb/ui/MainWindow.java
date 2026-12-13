package ets2painelweb.ui;

import static ets2painelweb.Language.tr;
import static ets2painelweb.ui.WindowComponents.*;

import ets2painelweb.Language;
import ets2painelweb.config.AppConfig;
import ets2painelweb.config.PersistedSettings;
import ets2painelweb.keys.GameKeyPressService;
import ets2painelweb.setup.GamePlugins;
import ets2painelweb.setup.PluginInstaller.Game;
import ets2painelweb.telemetry.RunningGameDetector;
import ets2painelweb.telemetry.TelemetryJsonSource;
import ets2painelweb.web.WebServer;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

public final class MainWindow extends JFrame {
    private static final long serialVersionUID = 1L;
    private static final int MAX_LOG_LINES = 300;
    private static final int MAX_RECENT_EVENTS = 3;
    private static final Dimension MINIMUM_SIZE = new Dimension(800, 560);
    private static final Dimension INITIAL_SIZE = new Dimension(960, 680);

    private enum Page { OVERVIEW, PANELS, NETWORK, KEYS, PLUGINS, LOGS, SETTINGS }

    private final AppConfig config;
    private final PersistedSettings settings;
    private final TelemetryJsonSource telemetry;
    private final Runnable onReinstall;
    private final Runnable onUninstall;
    private final Runnable onExit;
    private final KeyEditor keyEditor;

    private final JComboBox<Ipv4NetworkInterface> interfaces = new JComboBox<>();
    private final JTextArea log = new JTextArea();
    private final Deque<String> recentEvents = new ArrayDeque<>();
    private final Timer statusTimer;

    private JLabel gameValue, gameDetail, telemetryValue, telemetryDetail, footer;
    private JTextField networkUrlField, apiUrlField;
    private DashboardQrPanel connection;
    private DashboardCatalog catalog;
    private NetworkDiagnostics diagnostics;
    private PluginPanel ets2Plugin, atsPlugin;
    private JTextArea recentLog;
    private JPanel pages;
    private Page currentPage = Page.OVERVIEW;
    private String dashboardUrl = "", apiUrl = "";
    private boolean refreshingInterfaces;
    private TrayIcon trayIcon;
    private boolean trayHintShown;

    public MainWindow(AppConfig config, PersistedSettings settings, TelemetryJsonSource telemetry,
                      GameKeyPressService keys, Runnable onReinstall, Runnable onUninstall, Runnable onExit) {
        super("ETS2 Dashboard Web " + AppConfig.version());
        this.config = config;
        this.settings = settings;
        this.telemetry = telemetry;
        this.onReinstall = () -> runSetup(onReinstall);
        this.onUninstall = () -> runSetup(onUninstall);
        keyEditor = new KeyEditor(keys, config.keysFile());
        this.onExit = () -> {
            if (keyEditor.canClose()) onExit.run();
        };

        Image icon = loadIcon();
        if (icon != null) setIconImage(icon);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { MainWindow.this.onExit.run(); }
            @Override public void windowIconified(WindowEvent e) { minimizeToTray(); }
        });

        log.setEditable(false);
        log.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        interfaces.addActionListener(e -> {
            if (!refreshingInterfaces) onInterfaceChanged();
        });
        rebuild();
        setMinimumSize(MINIMUM_SIZE);
        setSize(INITIAL_SIZE);
        setLocationRelativeTo(null);

        keys.addKeyPressLogListener(line -> SwingUtilities.invokeLater(() -> appendLog(line)));
        refreshInterfaces();
        setupTray(icon);
        statusTimer = new Timer(1000, e -> updateStatus());
        statusTimer.start();
        updateStatus();
        appendLog(tr("Сервер запущен на порту ", "Server started on port ") + config.port());
        if (config.keysAnyWindow())
            appendLog(tr("Внимание: KeysAnyWindow=true. Клавиши отправляются в ЛЮБОЕ активное окно.",
                    "Warning: KeysAnyWindow=true sends keys to ANY active window."));
    }

    private void rebuild() {
        setJMenuBar(menu());
        JPanel root = new JPanel(new BorderLayout());
        pages = new JPanel(new CardLayout());
        pages.add(scrollPage(overview()), Page.OVERVIEW.name());
        catalog = new DashboardCatalog(config.htmlDir(), this::open, this::copy);
        pages.add(scrollPage(catalog.page), Page.PANELS.name());
        pages.add(scrollPage(network()), Page.NETWORK.name());
        pages.add(scrollPage(keyEditor.build()), Page.KEYS.name());
        pages.add(scrollPage(plugins()), Page.PLUGINS.name());
        pages.add(logs(), Page.LOGS.name());
        pages.add(scrollPage(preferences()), Page.SETTINGS.name());
        root.add(sidebar(), BorderLayout.WEST);
        root.add(pages, BorderLayout.CENTER);
        setContentPane(root);
        showPage(currentPage);
        onInterfaceChanged();
        updateStatus();
        updateRecentLog();
        revalidate();
        repaint();
    }

    private JPanel sidebar() {
        JPanel side = new JPanel(new BorderLayout(0, 20));
        side.setPreferredSize(new Dimension(190, 0));
        side.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 0, 1, borderColor()),
                new EmptyBorder(20, 12, 16, 12)));
        JPanel brand = new JPanel();
        brand.setLayout(new BoxLayout(brand, BoxLayout.Y_AXIS));
        Image icon = getIconImage();
        if (icon != null) {
            JLabel mark = new JLabel(new ImageIcon(icon.getScaledInstance(36, 36, Image.SCALE_SMOOTH)));
            mark.setAlignmentX(Component.LEFT_ALIGNMENT);
            brand.add(mark);
            brand.add(Box.createVerticalStrut(8));
        }
        JLabel name = label("ETS2 Dashboard", 16, true);
        name.setAlignmentX(Component.LEFT_ALIGNMENT);
        brand.add(name);
        JLabel subtitle = new JLabel("WEB  /  ETS2 & ATS");
        subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        brand.add(subtitle);
        side.add(brand, BorderLayout.NORTH);

        JPanel nav = new JPanel();
        nav.setLayout(new BoxLayout(nav, BoxLayout.Y_AXIS));
        ButtonGroup group = new ButtonGroup();
        for (Page page : Page.values()) {
            JToggleButton button = new JToggleButton(pageName(page));
            button.setHorizontalAlignment(SwingConstants.LEFT);
            button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
            button.setPreferredSize(new Dimension(160, 40));
            button.setAlignmentX(Component.LEFT_ALIGNMENT);
            button.setSelected(currentPage == page);
            button.addActionListener(e -> showPage(page));
            group.add(button);
            nav.add(button);
            nav.add(Box.createVerticalStrut(6));
        }
        side.add(nav, BorderLayout.CENTER);
        JPanel bottom = new JPanel();
        bottom.setLayout(new BoxLayout(bottom, BoxLayout.Y_AXIS));
        bottom.add(new JLabel("v" + AppConfig.version()));
        bottom.add(new JLabel("TCP " + config.port()));
        side.add(bottom, BorderLayout.SOUTH);
        return side;
    }

    private static String pageName(Page page) {
        return switch (page) {
            case OVERVIEW -> tr("Обзор", "Overview");
            case PANELS -> tr("Панели", "Panels");
            case NETWORK -> tr("Сеть", "Network");
            case KEYS -> tr("Клавиши", "Keys");
            case PLUGINS -> tr("Плагины", "Plugins");
            case LOGS -> tr("Журнал", "Logs");
            case SETTINGS -> tr("Настройки", "Settings");
        };
    }

    private void showPage(Page page) {
        currentPage = page;
        if (page == Page.PLUGINS) refreshPlugins();
        ((CardLayout) pages.getLayout()).show(pages, page.name());
    }

    private JPanel overview() {
        JPanel panel = page(pageName(Page.OVERVIEW), tr("Состояние сервера и подключение приборной панели.",
                "Server status and dashboard connection."));
        JPanel status = new JPanel(new GridLayout(1, 2, 12, 0));
        status.setOpaque(false);
        gameValue = label(" ", 17, true);
        gameDetail = new JLabel(" ");
        telemetryValue = label(" ", 17, true);
        telemetryDetail = new JLabel(" ");
        status.add(card(tr("ИГРА", "GAME"), gameValue, gameDetail));
        status.add(card(tr("ТЕЛЕМЕТРИЯ", "TELEMETRY"), telemetryValue, telemetryDetail));
        addSection(panel, status);

        connection = new DashboardQrPanel(() -> open(dashboardUrl), () -> copy(dashboardUrl));
        addSection(panel, card(tr("Подключение устройства", "Connect a device"), connection));

        recentLog = new JTextArea(3, 1);
        recentLog.setEditable(false);
        recentLog.setLineWrap(true);
        recentLog.setWrapStyleWord(true);
        recentLog.setOpaque(false);
        recentLog.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JScrollPane recentScroll = new JScrollPane(recentLog,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        recentScroll.setBorder(BorderFactory.createEmptyBorder());
        recentScroll.setPreferredSize(new Dimension(300, 66));
        addSection(panel, card(tr("Последние события", "Recent events"), recentScroll));

        footer = new JLabel(" ");
        addSection(panel, footer);
        if (config.keysAnyWindow()) {
            JLabel warning = new JLabel(tr("Внимание: клавиши разрешены в любом активном окне!",
                    "Warning: keys can be sent to any active window!"));
            warning.setForeground(warningColor());
            addSection(panel, warning);
        }
        return panel;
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
        diagnostics = new NetworkDiagnostics(config.port());
        addSection(panel, diagnostics.panel());
        addSection(panel, card(tr("Адрес приборной панели", "Dashboard URL"), networkUrlField,
                actions(primaryButton(tr("Открыть", "Open"), () -> open(dashboardUrl)),
                        button(tr("Копировать", "Copy"), () -> copy(dashboardUrl)))));
        addSection(panel, card(tr("API телеметрии (JSON)", "Telemetry API (JSON)"), apiUrlField,
                actions(button(tr("Открыть JSON", "Open JSON"), () -> open(apiUrl)),
                        button(tr("Копировать", "Copy"), () -> copy(apiUrl)))));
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
        ets2Plugin = new PluginPanel(plugins, Game.ETS2);
        atsPlugin = new PluginPanel(plugins, Game.ATS);
        addSection(panel, ets2Plugin.panel());
        addSection(panel, atsPlugin.panel());
        addSection(panel, actions(button(tr("Проверить снова", "Check again"), this::refreshPlugins)));
        addSection(panel, card(tr("Обе игры и брандмауэр", "Both games and firewall"),
                actions(button(tr("Мастер установки…", "Setup wizard…"), onReinstall),
                        button(tr("Удалить плагины и правило…", "Remove plugins and rule…"), onUninstall))));
        return panel;
    }

    private JPanel logs() {
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setBorder(new EmptyBorder(22, 24, 22, 24));
        JPanel header = new JPanel();
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        header.add(label(pageName(Page.LOGS), 26, true));
        header.add(new JLabel(tr("События сервера и отправленные клавиши (до 300 строк).",
                "Server events and keys sent to the game (up to 300 lines).")));
        panel.add(header, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(log);
        panel.add(scroll, BorderLayout.CENTER);
        panel.add(actions(button(tr("Копировать журнал", "Copy log"), () -> copy(log.getText())),
                button(tr("Открыть папку приложения", "Open application folder"), this::openFolder)), BorderLayout.SOUTH);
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
        addSection(panel, card(tr("Оформление", "Appearance"), themeChoices,
                new JLabel(tr("Системная тема использует стандартное оформление ОС.",
                        "System uses the operating system's native look and feel."))));
        addSection(panel, card(tr("Язык", "Language"), languageChoices));
        addSection(panel, card(tr("Приложение", "Application"),
                new JLabel("ETS2 Dashboard Web " + AppConfig.version()),
                actions(button(tr("Папка приложения", "Application folder"), this::openFolder),
                        button(tr("Руководство", "User guide"), this::openGuide))));
        return panel;
    }

    private JMenuBar menu() {
        JMenuBar bar = new JMenuBar();
        JMenu server = new JMenu(tr("Сервер", "Server"));
        server.add(item(tr("Открыть панель в браузере", "Open dashboard in browser"), () -> open(dashboardUrl)));
        server.add(item(tr("Открыть папку приложения", "Open application folder"), this::openFolder));
        server.addSeparator();
        server.add(item(tr("Переустановить плагин игры…", "Reinstall game plugin…"), onReinstall));
        server.add(item(tr("Удалить плагин и правило брандмауэра…", "Remove plugin and firewall rule…"), onUninstall));
        server.addSeparator();
        server.add(item(tr("Выход", "Exit"), onExit));
        JMenu languages = new JMenu(tr("Язык", "Language"));
        languages.add(item("Русский", () -> changeLanguage("ru")));
        languages.add(item("English", () -> changeLanguage("en")));
        JMenu help = new JMenu(tr("Справка", "Help"));
        help.add(item(tr("Руководство", "User guide"), this::openGuide));
        help.add(item(tr("Данные телеметрии (JSON)", "Telemetry data (JSON)"), () -> open(apiUrl)));
        bar.add(server);
        bar.add(languages);
        bar.add(help);
        return bar;
    }

    private void changeLanguage(String language) {
        if (language.equals(settings.language)) return;
        settings.language = language;
        settings.save();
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
        settings.theme = theme;
        settings.save();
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

    private void onInterfaceChanged() {
        Ipv4NetworkInterface n = (Ipv4NetworkInterface) interfaces.getSelectedItem();
        if (n == null) return;
        String base = "http://" + n.ip() + ":" + config.port();
        dashboardUrl = base + "/";
        apiUrl = base + WebServer.TELEMETRY_PATH;
        diagnostics.reset(dashboardUrl, n.localOnly());
        connection.updateAddress(n, dashboardUrl);
        catalog.updateAddress(n, dashboardUrl);
        networkUrlField.setText(dashboardUrl);
        apiUrlField.setText(apiUrl);
        if (!n.id().equals(settings.defaultNetworkInterface)) {
            settings.defaultNetworkInterface = n.id();
            settings.save();
        }
        if (trayIcon != null) trayIcon.setToolTip("ETS2 Dashboard Web - " + base);
    }

    private void updateStatus() {
        TelemetryJsonSource.Status status = telemetry.status();
        String game = RunningGameDetector.lastSeenGameShortNameOrNull();
        boolean running = status == TelemetryJsonSource.Status.CONNECTED || status == TelemetryJsonSource.Status.GAME_RUNNING;
        gameValue.setText(running ? (game == null ? tr("Игра запущена", "Game running") : game)
                : status == TelemetryJsonSource.Status.TEST_FILE ? tr("Тестовый режим", "Test mode")
                : tr("Не запущена", "Not running"));
        gameDetail.setText(running ? tr("Процесс обнаружен", "Process detected")
                : status == TelemetryJsonSource.Status.TEST_FILE ? tr("Без подключения к игре", "No game connection required")
                : tr("Ожидание ETS2 / ATS", "Waiting for ETS2 / ATS"));
        gameValue.setForeground(running ? successColor() : UIManager.getColor("Label.foreground"));
        switch (status) {
            case CONNECTED -> {
                telemetryValue.setText(tr("Подключена", "Connected"));
                telemetryDetail.setText(tr("Плагин доступен", "Plugin available"));
                telemetryValue.setForeground(successColor());
            }
            case GAME_RUNNING -> {
                telemetryValue.setText(tr("Ожидание", "Waiting"));
                telemetryDetail.setText(tr("Ожидание плагина", "Waiting for plugin"));
                telemetryValue.setForeground(warningColor());
            }
            case TEST_FILE -> {
                telemetryValue.setText(tr("Тестовые данные", "Test data"));
                telemetryDetail.setText("Ets2TestTelemetry.json");
                telemetryValue.setForeground(warningColor());
            }
            default -> {
                telemetryValue.setText(tr("Нет подключения", "Disconnected"));
                telemetryDetail.setText(tr("Запустите игру", "Start the game"));
                telemetryValue.setForeground(UIManager.getColor("Label.foreground"));
            }
        }
        footer.setText(tr("Сервер запущен • TCP ", "Server running • TCP ") + config.port());
        footer.setForeground(successColor());
    }

    private void copy(String text) {
        try {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
        } catch (RuntimeException ex) {
            JOptionPane.showMessageDialog(this, tr("Не удалось скопировать текст.", "Could not copy text."),
                    getTitle(), JOptionPane.WARNING_MESSAGE);
        }
    }

    public void appendLog(String line) {
        log.append(line + "\n");
        int extra = log.getLineCount() - 1 - MAX_LOG_LINES;
        if (extra > 0) {
            try {
                log.replaceRange("", 0, log.getLineEndOffset(extra - 1));
            } catch (javax.swing.text.BadLocationException ignored) {}
        }
        log.setCaretPosition(log.getDocument().getLength());
        recentEvents.addFirst(line);
        while (recentEvents.size() > MAX_RECENT_EVENTS) recentEvents.removeLast();
        updateRecentLog();
    }

    private void updateRecentLog() {
        recentLog.setText(String.join("\n", recentEvents));
        recentLog.setCaretPosition(0);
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
        trayIcon = new TrayIcon(icon, "ETS2 Dashboard Web", menu);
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
        try (InputStream in = MainWindow.class.getResourceAsStream("/app-icon.png")) {
            return in == null ? null : ImageIO.read(in);
        } catch (IOException e) {
            return null;
        }
    }
}
