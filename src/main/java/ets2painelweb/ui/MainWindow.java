package ets2painelweb.ui;

import static ets2painelweb.Language.tr;

import ets2painelweb.config.AppConfig;
import ets2painelweb.config.PersistedSettings;
import ets2painelweb.keys.GameKeyPressService;
import ets2painelweb.telemetry.RunningGameDetector;
import ets2painelweb.telemetry.TelemetryJsonSource;
import ets2painelweb.web.WebServer;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.List;

public final class MainWindow extends JFrame {

    private static final Color GREEN = new Color(0, 120, 40);
    private static final Color TEAL = new Color(0, 128, 128);
    private static final Color RED = new Color(240, 55, 30);
    private static final int MAX_LOG_LINES = 300;

    private final AppConfig config;
    private final PersistedSettings settings;
    private final TelemetryJsonSource telemetry;
    private final Runnable onReinstall;
    private final Runnable onUninstall;
    private final Runnable onExit;

    private final JLabel statusLabel = new JLabel(" ");
    private final JLabel ipLabel = new JLabel(" ");
    private final JComboBox<Ipv4NetworkInterface> interfaces = new JComboBox<>();
    private final JLabel appUrl = link();
    private final JLabel apiUrl = link();
    private final JTextArea log = new JTextArea(12, 60);
    private TrayIcon trayIcon;
    private boolean trayHintShown;

    public MainWindow(AppConfig config, PersistedSettings settings, TelemetryJsonSource telemetry, GameKeyPressService keys,
                      Runnable onReinstall, Runnable onUninstall, Runnable onExit) {
        super("ETS2 Dashboard Web " + AppConfig.version());
        this.config = config;
        this.settings = settings;
        this.telemetry = telemetry;
        this.onReinstall = onReinstall;
        this.onUninstall = onUninstall;
        this.onExit = onExit;

        Image icon = loadIcon();
        if (icon != null) setIconImage(icon);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { onExit.run(); }
            @Override public void windowIconified(WindowEvent e) { minimizeToTray(); }
        });

        setJMenuBar(menu());
        setContentPane(content());
        pack();
        setMinimumSize(new Dimension(560, 420));
        setLocationRelativeTo(null);

        keys.addKeyPressLogListener(line -> SwingUtilities.invokeLater(() -> appendLog(line)));
        interfaces.addActionListener(e -> onInterfaceChanged());
        loadInterfaces();
        setupTray(icon);

        new Timer(1000, e -> updateStatus()).start();
        updateStatus();
        appendLog(tr("Сервер запущен на порту ", "Server started on port ") + config.port() + tr(". Откройте адрес панели на телефоне или планшете.", ". Open the dashboard URL on your phone or tablet."));
        if (config.keysAnyWindow())
            appendLog(tr("Внимание! KeysAnyWindow=true. Клавиши отправляются в ЛЮБОЕ активное окно (тестовый режим).", "Warning! KeysAnyWindow=true sends keys to ANY active window (test mode)."));
    }

    private JMenuBar menu() {
        JMenuBar bar = new JMenuBar();
        JMenu server = new JMenu(tr("Сервер", "Server"));
        server.add(item(tr("Открыть панель в браузере", "Open dashboard in browser"), () -> open(appUrl.getText())));
        server.add(item(tr("Открыть папку приложения", "Open application folder"), () -> openFolder()));
        server.addSeparator();
        server.add(item(tr("Переустановить плагин игры…", "Reinstall game plugin…"), onReinstall));
        server.add(item(tr("Удалить плагин и правило брандмауэра…", "Remove plugin and firewall rule…"), onUninstall));
        server.addSeparator();
        server.add(item(tr("Выход", "Exit"), onExit));
        JMenu help = new JMenu(tr("Справка", "Help"));
        help.add(item(tr("Руководство", "User guide"), () -> open(config.home().resolve(tr("README.md", "README.en.md")).toUri().toString())));
        help.add(item(tr("Данные телеметрии (JSON)", "Telemetry data (JSON)"), () -> open(apiUrl.getText())));
        bar.add(server);
        JMenu languages = new JMenu(tr("Язык", "Language"));
        languages.add(item("Русский", () -> changeLanguage("ru")));
        languages.add(item("English", () -> changeLanguage("en")));
        bar.add(languages);
        bar.add(help);
        return bar;
    }

    private void changeLanguage(String language) {
        if (language.equals(settings.language)) return;
        settings.language = language;
        settings.save();
        ets2painelweb.Language.select(language);
        removeTrayIcon();
        trayIcon = null;
        setJMenuBar(menu());
        setContentPane(content());
        interfaces.repaint();
        updateStatus();
        setupTray(getIconImage());
        pack();
    }

    private JPanel content() {
        JPanel p = new JPanel(new BorderLayout(8, 8));
        p.setBorder(new EmptyBorder(12, 12, 12, 12));

        JPanel grid = new JPanel(new GridBagLayout());
        GridBagConstraints l = new GridBagConstraints();
        l.anchor = GridBagConstraints.WEST;
        l.insets = new Insets(3, 0, 3, 10);
        GridBagConstraints v = (GridBagConstraints) l.clone();
        v.gridx = 1;
        v.weightx = 1;
        v.fill = GridBagConstraints.HORIZONTAL;

        statusLabel.setFont(statusLabel.getFont().deriveFont(Font.BOLD, 14f));
        row(grid, l, v, 0, tr("Статус:", "Status:"), statusLabel);
        row(grid, l, v, 1, tr("Сеть:", "Network:"), interfaces);
        row(grid, l, v, 2, tr("IP компьютера:", "PC address:"), ipLabel);
        row(grid, l, v, 3, tr("Адрес панели:", "Dashboard URL:"), appUrl);
        row(grid, l, v, 4, tr("API телеметрии:", "Telemetry API:"), apiUrl);
        p.add(grid, BorderLayout.NORTH);

        log.setEditable(false);
        log.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JScrollPane sp = new JScrollPane(log);
        sp.setBorder(BorderFactory.createTitledBorder(tr("Кнопки панели и отправленные в игру клавиши", "Dashboard controls and keys sent to the game")));
        p.add(sp, BorderLayout.CENTER);


        return p;
    }

    private static void row(JPanel grid, GridBagConstraints l, GridBagConstraints v, int y, String label, JComponent c) {
        l.gridy = y;
        v.gridy = y;
        grid.add(new JLabel(label), l);
        grid.add(c, v);
    }

    private void loadInterfaces() {
        List<Ipv4NetworkInterface> list = Ipv4NetworkInterface.listActiveLocalNetworkFirst();
        for (Ipv4NetworkInterface n : list) interfaces.addItem(n);
        Ipv4NetworkInterface chosen = list.stream().filter(n -> n.id().equals(settings.defaultNetworkInterface))
                .findFirst().orElse(list.get(0));
        interfaces.setSelectedItem(chosen);
        onInterfaceChanged();
    }

    private void onInterfaceChanged() {
        Ipv4NetworkInterface n = (Ipv4NetworkInterface) interfaces.getSelectedItem();
        if (n == null) return;
        String base = "http://" + n.ip() + ":" + config.port();
        appUrl.setText(base + "/");
        apiUrl.setText(base + WebServer.TELEMETRY_PATH);
        ipLabel.setText(n.ip());
        if (!n.id().equals(settings.defaultNetworkInterface)) {
            settings.defaultNetworkInterface = n.id();
            settings.save();
        }
        if (trayIcon != null) trayIcon.setToolTip("ETS2 Dashboard Web - " + base);
    }

    private void updateStatus() {
        String game = RunningGameDetector.lastSeenGameShortNameOrNull();
        switch (telemetry.status()) {
            case TEST_FILE -> setStatus(tr("Тестовые данные (Ets2TestTelemetry.json)", "Test data (Ets2TestTelemetry.json)"), GREEN);
            case CONNECTED -> setStatus(tr("Подключено к игре (", "Connected to game (") + game + ")", GREEN);
            case GAME_RUNNING -> setStatus(tr("Игра запущена (", "Game running (") + game + tr("), ожидание плагина телеметрии", "), waiting for the telemetry plugin"), TEAL);
            default -> setStatus(tr("Игра не запущена", "Game not running"), RED);
        }
    }

    private void setStatus(String text, Color color) {
        if (!text.equals(statusLabel.getText())) {
            statusLabel.setText(text);
            statusLabel.setForeground(color);
        }
    }

    public void appendLog(String line) {
        log.append(line + "\n");
        int extra = log.getLineCount() - MAX_LOG_LINES;
        if (extra > 0) {
            try {
                log.replaceRange("", 0, log.getLineEndOffset(extra - 1));
            } catch (Exception ignored) {
            }
        }
        log.setCaretPosition(log.getDocument().getLength());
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
            trayIcon.displayMessage("ETS2 Dashboard Web", tr("Приложение работает в фоне. Дважды щёлкните, чтобы открыть окно.", "Still running. Double-click to open."), TrayIcon.MessageType.INFO);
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
    }

    private static JMenuItem item(String text, Runnable action) {
        JMenuItem i = new JMenuItem(text);
        i.addActionListener(e -> action.run());
        return i;
    }

    private static JLabel link() {
        JLabel l = new JLabel(" ");
        l.setForeground(new Color(0, 90, 200));
        l.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        l.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { open(l.getText()); }
        });
        return l;
    }

    static void open(String url) {
        try {
            if (Desktop.isDesktopSupported()) Desktop.getDesktop().browse(URI.create(url.trim()));
        } catch (IOException | IllegalArgumentException ignored) {
        }
    }

    private void openFolder() {
        try {
            Desktop.getDesktop().open(config.home().toFile());
        } catch (IOException | RuntimeException ignored) {
        }
    }

    static Image loadIcon() {
        try (InputStream in = MainWindow.class.getResourceAsStream("/app-icon.png")) {
            return in == null ? null : ImageIO.read(in);
        } catch (IOException e) {
            return null;
        }
    }
}
