package ets2painelweb.runtime;

import ets2painelweb.broadcast.TelemetryBroadcaster;
import ets2painelweb.config.AppConfig;
import ets2painelweb.keys.GameKeyPressService;
import ets2painelweb.telemetry.TelemetryJsonSource;
import ets2painelweb.web.WebServer;

/** Owns the same resources in console and desktop mode. */
public final class ApplicationRuntime implements AutoCloseable {
    private final TelemetryJsonSource source;
    private final WebServer web;
    private final TelemetryBroadcaster broadcast;
    private boolean closed;

    public ApplicationRuntime(AppConfig config, GameKeyPressService keys, TelemetryJsonSource source) {
        this.source = source;
        web = new WebServer(config, source, keys);
        broadcast = new TelemetryBroadcaster(config, source);
    }

    public synchronized void start(int port) {
        if (closed) throw new IllegalStateException("Runtime already closed");
        try {
            web.start(port);
            broadcast.start();
        } catch (RuntimeException failure) {
            try { close(); }
            catch (RuntimeException cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
    }

    @Override public synchronized void close() {
        if (closed) return;
        closed = true;
        try {
            broadcast.close();
        } finally {
            try { web.close(); }
            finally { source.close(); }
        }
    }
}
