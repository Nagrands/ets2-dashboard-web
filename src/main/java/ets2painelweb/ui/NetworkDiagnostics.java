package ets2painelweb.ui;

import com.fasterxml.jackson.databind.ObjectMapper;
import ets2painelweb.setup.LocalSubnetFirewallRule;
import ets2painelweb.web.WebServer;

import javax.swing.*;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.Proxy;
import java.net.URI;
import java.util.concurrent.ExecutionException;

import static ets2painelweb.Language.tr;
import static ets2painelweb.ui.WindowComponents.*;

final class NetworkDiagnostics {
    private int port;
    private final EventLog events;
    private final JLabel scope = new JLabel(" ");
    private final JLabel http = new JLabel(" ");
    private final JLabel firewall = new JLabel(" ");
    private final JButton check = button(tr("Проверить", "Check"), this::run);
    private final JButton allow = button(tr("Доступ из локальной сети", "Allow LAN access"), this::allowLan);
    private String address;
    private int revision;

    NetworkDiagnostics(int port, EventLog events) {
        this.events = events;
        this.port = port;
    }

    JPanel panel() {
        scope.setFont(ThemeManager.font(false, 13));
        http.setIcon(DashboardIcon.NETWORK);
        firewall.setIcon(DashboardIcon.INFO);
        check.setIcon(DashboardIcon.RESTART);
        JPanel results = new JPanel(new java.awt.GridLayout(1, 2, 12, 4));
        results.add(http);
        results.add(firewall);
        results.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override public void componentResized(java.awt.event.ComponentEvent e) {
                java.awt.GridLayout layout = (java.awt.GridLayout) results.getLayout();
                int rows = results.getWidth() < 905 ? 2 : 1;
                if (rows == layout.getRows()) return;
                layout.setRows(rows);
                results.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, results.getPreferredSize().height));
                results.revalidate();
            }
        });
        return card(tr("Диагностика сети", "Network diagnostics"), scope, results, actions(check, allow));
    }

    private void allowLan() {
        int request = ++revision;
        int tcp = port;
        allow.setEnabled(false);
        check.setEnabled(false);
        java.util.concurrent.CompletableFuture.runAsync(() -> {
            try { new LocalSubnetFirewallRule(tcp).createAsAdministrator(); }
            catch (IOException e) { throw new java.util.concurrent.CompletionException(e); }
        }).whenCompleteAsync((result, error) -> {
            if (request != revision) return;
            check.setEnabled(true);
            allow.setEnabled(error != null);
            firewall.setText(error == null ? tr("Правило настроено", "Rule configured")
                    : tr("Правило не создано. Проверьте права.", "Rule not created. Check permissions."));
        }, SwingUtilities::invokeLater);
    }

    void reset(String address, boolean localOnly, int port) {
        this.port = port;
        allow.setVisible(!localOnly && !address.isEmpty());
        allow.setEnabled(true);
        revision++;
        this.address = address;
        check.setEnabled(!address.isEmpty());
        scope.setText(localOnly ? tr("Этот адрес доступен только на этом ПК.", "This address only works on this PC.")
                : tr("Проверка с этого ПК не гарантирует доступ с телефона.",
                     "A check from this PC cannot confirm access from your phone."));
        http.setText(tr("Сервер ещё не проверен.", "Server not checked yet."));
        firewall.setText(tr("Правило брандмауэра не проверено.", "Firewall rule not checked."));
    }

    static int panelCount(String address) throws IOException {
        var url = URI.create(address).resolve(WebServer.SKIN_LIST_PATH).toURL();
        var connection = (HttpURLConnection) url.openConnection(Proxy.NO_PROXY);
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(2000);
        connection.setReadTimeout(2000);
        connection.setUseCaches(false);
        try {
            if (connection.getResponseCode() != 200) return -1;
            try (var input = connection.getInputStream()) {
                var skins = new ObjectMapper().readTree(input).path("skins");
                return skins.isArray() ? skins.size() : -1;
            }
        } finally {
            connection.disconnect();
        }
    }

    private record Result(int count, boolean rule) {}

    private void run() {
        int request = ++revision;
        int port = this.port;
        String target = address;
        check.setEnabled(false);
        http.setText(tr("Проверка…", "Checking…"));
        firewall.setText(" ");
        new SwingWorker<Result, Void>() {
            @Override protected Result doInBackground() {
                int count;
                try {
                    count = panelCount(target);
                } catch (IOException e) {
                    count = -1;
                }
                return new Result(count, new LocalSubnetFirewallRule(port).exists());
            }

            @Override protected void done() {
                if (request != revision) return;
                check.setEnabled(true);
                try {
                    Result result = get();
                    EventLog.Level level = result.count < 0 ? EventLog.Level.ERROR
                            : result.rule && result.count > 0 ? EventLog.Level.SUCCESS : EventLog.Level.WARNING;
                    events.add(level, () -> target + (result.count < 0 ? tr(" Нет ответа", " No response")
                            : tr(" Панелей: ", " Panels: ") + result.count)
                            + (result.rule ? tr(" · Правило найдено", " · Rule found")
                            : tr(" · Правило не подтверждено", " · Rule not confirmed")));
                    http.setText(result.count < 0 ? tr("Нет ответа Dashboard. Обновите список адаптеров.",
                            "No Dashboard response. Refresh the adapter list.")
                            : tr("Сервер отвечает. Панелей: ", "Server responding. Panels: ") + result.count);
                    firewall.setText((result.rule ? tr("Правило Windows найдено", "Windows rule found")
                            : tr("Правило Windows не подтверждено", "Windows rule not confirmed")) + " · TCP " + port);
                } catch (InterruptedException | ExecutionException e) {
                    events.add(EventLog.Level.ERROR, () -> tr("Ошибка проверки сети: ", "Network check failed: ") + target);
                    http.setText(tr("Проверка не удалась.", "Check failed."));
                }
            }
        }.execute();
    }
}
