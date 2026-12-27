package ets2painelweb.runtime;

import ets2painelweb.broadcast.TelemetryBroadcaster;
import ets2painelweb.config.AppConfig;
import ets2painelweb.keys.GameKeyPressService;
import ets2painelweb.telemetry.TelemetryJsonSource;
import ets2painelweb.web.*;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import static ets2painelweb.Language.tr;

/** Only the HTTP/WebSocket listener and its clients belong to a single binding. */
public final class ApplicationRuntime implements AutoCloseable {
    private final TelemetryJsonSource source;
    private final TelemetryBroadcaster broadcast;
    private final GameKeyPressService keys;
    private final AppConfig config;
    private final RouteMaps maps;
    private final IntSupplier rate;
    private volatile WebServer web;
    private boolean closed, initialized;
    private String address = "";

    public ApplicationRuntime(AppConfig config, GameKeyPressService keys, TelemetryJsonSource source) {
        this(config, keys, source, () -> 30);
    }

    public ApplicationRuntime(AppConfig config, GameKeyPressService keys, TelemetryJsonSource source, IntSupplier rate) {
        this.source = source;
        this.config = config;
        this.keys = keys;
        this.rate = rate;
        maps = new RouteMaps(config.htmlDir().toAbsolutePath().normalize().getParent());
        broadcast = new TelemetryBroadcaster(config, source);
    }

    public WebServer.Connections connections() {
        var current = web;
        return current == null ? new WebServer.Connections(0, 0) : current.connections();
    }

    public MapControl maps() { return maps; }
    public boolean running() { return web != null; }
    public void start(int port) { start(port, null); }
    public void start(int port, String game) { start(port,game,null); }
    public void start(int port, String game, String manual) { start("", port, game, manual); }

    public synchronized void start(String ip, int port, String game, String manual) {
        if (closed || running()) throw new IllegalStateException();
        if (!initialized) {
            maps.start(game, manual);
            broadcast.start();
            initialized = true;
        }
        rebind(ip, port, () -> true);
    }

    private void listen(String ip, int port) {
        var next = new WebServer(config.htmlDir(), source, keys, AppConfig.version(), rate, maps);
        try {
            next.start(ip, port);
            web = next;
        } catch (RuntimeException failure) {
            try { next.close(); } catch (RuntimeException cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
    }

    private static boolean localAddress(String ip) {
        if (!ip.matches("[0-9]{1,3}([.][0-9]{1,3}){3}")) return false;
        try {
            var address = java.net.InetAddress.getByName(ip);
            var adapter = java.net.NetworkInterface.getByInetAddress(address);
            return address.getHostAddress().equals(ip) && adapter != null && adapter.isUp();
        } catch (java.io.IOException unavailable) { return false; }
    }

    private void stopListener() {
        var old = web;
        web = null;
        if (old != null) old.close();
    }

    public synchronized void rebind(String ip, int port, BooleanSupplier commit) {
        if (closed) throw new IllegalStateException();
        if (port < 1 || port > 65535) throw new IllegalArgumentException("TCP 1–65535");
        if (!ip.isEmpty() && !localAddress(ip))
            throw new IllegalArgumentException(tr("IP недоступен: ", "IP unavailable: ") + ip);
        boolean restore = running();
        try {
            stopListener();
            listen(ip, port);
            if (!commit.getAsBoolean())
                throw new IllegalStateException(tr("Ошибка записи настроек", "Settings write failed"));
            config.setPort(port);
            address = ip;
        } catch (RuntimeException failure) {
            try {
                stopListener();
                if (restore) listen(address, config.port());
            } catch (RuntimeException rollback) { failure.addSuppressed(rollback); }
            throw failure;
        }
    }

    @Override public synchronized void close() {
        if (closed) return;
        closed = true;
        try { stopListener(); }
        finally {
            try { maps.close(); }
            finally { try { broadcast.close(); } finally { source.close(); } }
        }
    }
}
