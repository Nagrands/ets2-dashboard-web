package ets2painelweb.ui;

import ets2painelweb.keys.KeyActionWhitelist;
import ets2painelweb.telemetry.TelemetryJsonSource.Status;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

import static ets2painelweb.Language.tr;
import static ets2painelweb.ui.WindowComponents.*;

final class OverviewPanel {
    private final KeyActionWhitelist labels = KeyActionWhitelist.defaults();
    final JPanel page = new JPanel();
    final DashboardQrPanel connection;
    private final JLabel game = label(" ", 16, true);
    private final JLabel gameDetail = label(" ", 14, false);
    private final JLabel telemetry = label(" ", 16, true);
    private final JLabel telemetryDetail = label(" ", 14, false);
    private final JLabel[] messages = new JLabel[3];
    final JButton openLog = new JButton(tr("Журнал →", "Logs →"));
    final Readiness map = new Readiness(tr("Карта ETS2", "ETS2 map"), DashboardIcon.MAPS);
    private final Readiness panels = new Readiness(tr("Проверка панелей", "Dashboard check"), DashboardIcon.PANELS);
    private final JLabel[] times = new JLabel[3];
    private final JLabel[] symbols = new JLabel[3];

    OverviewPanel(Runnable open, Runnable copy, boolean anyWindow) {
        page.setLayout(new BoxLayout(page, BoxLayout.Y_AXIS));
        page.setBorder(new EmptyBorder(18, 22, 4, 22));
        JPanel title = new JPanel(new BorderLayout());
        JPanel heading = new JPanel(new BorderLayout());
        heading.add(label(tr("Обзор", "Overview"), 28, true));
        JLabel subtitle = label(tr("Состояние сервера и подключение устройств",
                "Server status and device connections"), 13, false);
        subtitle.setForeground(mutedColor());
        heading.add(subtitle, BorderLayout.SOUTH);
        title.add(heading);
        JLabel badge = new JLabel(tr("Сервер работает", "Server running")) {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color color = getForeground();
                g.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 33));
                g.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
                g.dispose();
                super.paintComponent(graphics);
            }
        };
        badge.setIcon(DashboardIcon.DOT);
        badge.setForeground(successColor());
        badge.setBorder(new EmptyBorder(3, 10, 3, 10));
        JPanel badgeSlot = new JPanel(new GridBagLayout());
        badgeSlot.add(badge);
        title.add(badgeSlot, BorderLayout.EAST);
        addSection(page, title);

        pair(page, 715, indicator(tr("Игра", "Game"), DashboardIcon.GAME, game, gameDetail),
                indicator(tr("Телеметрия", "Telemetry"), DashboardIcon.SIGNAL, telemetry, telemetryDetail));
        if (anyWindow) {
            JLabel warning = new JLabel(tr("Внимание: клавиши разрешены в любом активном окне!",
                    "Warning: keys can be sent to any active window!"));
            warning.setForeground(warningColor());
            addSection(page, warning);
        }
        connection = new DashboardQrPanel(open, copy);
        addSection(page, card(tr("Подключение устройства", "Connect a device"), connection));

        JPanel readiness = new JPanel(new GridLayout(1, 2, 24, 0));
        readiness.add(map);
        readiness.add(panels);
        addSection(page, card(tr("Готовность контента", "Content readiness"), readiness));

        JPanel rows = new JPanel(new GridLayout(3, 1, 0, 1));
        for (int i = 0; i < messages.length; i++) {
            JPanel row = new JPanel(new BorderLayout(6, 0));
            symbols[i] = new JLabel();
            messages[i] = label(" ", 14, false);
            messages[i].putClientProperty("html.disable", true);
            messages[i].setPreferredSize(new Dimension(1, 25));
            row.add(symbols[i], BorderLayout.WEST);
            row.add(messages[i], BorderLayout.CENTER);
            times[i] = label(" ", 12, false);
            times[i].setForeground(mutedColor());
            row.add(times[i], BorderLayout.EAST);
            row.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, borderColor()));
            rows.add(row);
        }
        JPanel recent = new JPanel(new BorderLayout(0, 4));
        JPanel header = new JPanel(new BorderLayout());
        header.add(label(tr("Последние события", "Recent events"), 16, true));
        openLog.setContentAreaFilled(false);
        openLog.setForeground(successColor());
        header.add(openLog, BorderLayout.EAST);
        recent.add(header, BorderLayout.NORTH);
        recent.add(rows);
        addSection(page, framed(recent));
    }

    void health(ets2painelweb.catalog.PanelHealth result) {
        boolean ok = result.problems().isEmpty();
        panels.update(ok ? tr("Проверено · ошибок нет", "Checked · no errors")
                        : tr("Ошибки · см. журнал", "Errors · see logs"),
                result.total() == 0 ? 0 : 100 * result.ready() / result.total(), false,
                result.ready() + " / " + result.total());
        panels.detail.setForeground(ok ? successColor() : warningColor());
    }

    static final class Readiness extends JPanel {
        final JLabel detail = label(tr("Ожидание", "Waiting"), 12, false);
        private final JLabel value = label("", 13, true);
        private final JProgressBar bar = new JProgressBar();

        Readiness(String name, DashboardIcon icon) {
            super(new BorderLayout(6, 4));
            JPanel header = new JPanel(new BorderLayout());
            JLabel title = label(name, 13, true);
            title.setIcon(icon);
            header.add(title);
            value.setForeground(successColor());
            header.add(value, BorderLayout.EAST);
            add(header, BorderLayout.NORTH);
            detail.setPreferredSize(new Dimension(1, 17));
            detail.setForeground(mutedColor());
            add(detail);
            bar.setPreferredSize(new Dimension(1, 6));
            bar.setBorderPainted(false);
            bar.setForeground(successColor());
            add(bar, BorderLayout.SOUTH);
        }

        void update(String text, int percent, boolean busy, String count) {
            detail.setText(text);
            detail.setToolTipText(text);
            value.setText(count);
            bar.setIndeterminate(busy);
            bar.setValue(percent);
        }
    }

    private JPanel indicator(String title, DashboardIcon icon, JLabel value, JLabel detail) {
        JLabel heading = label(title.toUpperCase(java.util.Locale.ROOT), 11, true);
        heading.setForeground(mutedColor());
        JLabel symbol = new JLabel(icon, SwingConstants.CENTER);
        symbol.setOpaque(true);
        symbol.setForeground(new Color(ThemeManager.isDark() ? 0x64dfcc : 0x006459));
        symbol.setBackground(new Color(ThemeManager.isDark() ? 0x12322f : 0xd7f4ef));
        symbol.setPreferredSize(new Dimension(42, 42));
        JPanel fields = new JPanel(new BorderLayout());
        fields.add(heading, BorderLayout.NORTH);
        fields.add(value);
        JPanel top = new JPanel(new BorderLayout(12, 0));
        top.add(symbol, BorderLayout.WEST);
        top.add(fields);
        JPanel rows = new JPanel(new BorderLayout(0, 10));
        rows.add(top);
        detail.setIcon(DashboardIcon.DOT);
        detail.setFont(detail.getFont().deriveFont(13f));
        detail.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, borderColor()),
                new EmptyBorder(6, 0, 0, 0)));
        rows.add(detail, BorderLayout.SOUTH);
        return framed(rows);
    }

    void updateStatus(Status status, String name) {
        boolean connected = status == Status.CONNECTED;
        boolean running = connected || status == Status.GAME_RUNNING;
        boolean test = status == Status.TEST_FILE;
        String gameName = "ETS2".equals(name) ? "Euro Truck Simulator 2"
                : "ATS".equals(name) ? "American Truck Simulator" : tr("Игра запущена", "Game running");
        game.setText(running ? gameName : test ? tr("Тестовый режим", "Test mode") : tr("Не запущена", "Not running"));
        gameDetail.setText(connected ? tr("Подключено", "Connected") : running ? tr("Игра запущена", "Game running")
                : test ? tr("Без подключения к игре", "No game required") : tr("Ожидание ETS2 / ATS", "Waiting for ETS2 / ATS"));
        gameDetail.setForeground(running ? successColor() : mutedColor());
        telemetry.setText(switch (status) {
            case CONNECTED -> tr("Активна", "Active");
            case GAME_RUNNING -> tr("Ожидание", "Waiting");
            case TEST_FILE -> tr("Тестовые данные", "Test data");
            case GAME_NOT_RUNNING -> tr("Нет подключения", "Disconnected");
        });
        telemetryDetail.setText(switch (status) {
            case CONNECTED -> tr("Плагин подключён", "Plugin connected");
            case GAME_RUNNING -> tr("Ожидание плагина", "Waiting for plugin");
            case TEST_FILE -> "Ets2TestTelemetry.json";
            case GAME_NOT_RUNNING -> tr("Запустите игру", "Start the game");
        });
        telemetryDetail.setForeground(connected ? successColor() : running || test ? warningColor() : mutedColor());
    }

    private String summary(EventLog.Entry entry) {
        var key = entry.key();
        if (key == null || entry.level() != EventLog.Level.SUCCESS) return entry.message().get();
        String action = key.actionName();
        String title = "hazard".equals(action) ? tr("Аварийная сигнализация", "Hazard lights")
                : labels.find(action).map(KeyActionWhitelist.Action::description).orElse(action);
        return title + " [" + key.keyName() + "]";
    }

    void updateEvents(EventLog log) {
        var entries = log.latest();
        for (int i = 0; i < messages.length; i++) {
            var entry = i < entries.size() ? entries.get(i) : null;
            times[i].setText(entry == null ? "" : entry.time());
            messages[i].setText(entry == null ? (i == 0 ? tr("Пока нет событий", "No events yet") : " ") : summary(entry).replace('\n', ' ').replace('\r', ' '));
            messages[i].setToolTipText(entry == null ? null : entry.toString());
            if (entry == null) {
                symbols[i].setIcon(null);
                continue;
            }
            symbols[i].setIcon(switch (entry.level()) {
                case SUCCESS -> entry.key() == null ? DashboardIcon.CHECK : DashboardIcon.KEYS;
                case INFO -> DashboardIcon.INFO;
                case WARNING, ERROR -> DashboardIcon.WARNING;
            });
            symbols[i].setForeground(switch (entry.level()) {
                case SUCCESS -> entry.key() == null ? successColor() : mutedColor();
                case INFO -> mutedColor();
                case WARNING -> warningColor();
                case ERROR -> ThemeManager.isDark() ? new Color(0xff9393) : new Color(0xa91a28);
            });
        }
    }
}
