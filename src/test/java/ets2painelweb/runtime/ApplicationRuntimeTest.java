package ets2painelweb.runtime;

import ets2painelweb.config.AppConfig;
import ets2painelweb.keys.*;
import ets2painelweb.telemetry.TelemetryJsonSource;
import java.net.ServerSocket;
import java.nio.file.Path;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ApplicationRuntimeTest {
    @Test void releasesResourcesAfterFailedStartAndRepeatedClose(@TempDir Path home) throws Exception {
        var config = AppConfig.fromProperties(home, new Properties());
        var source = new TelemetryJsonSource(config) {
            int closes;
            @Override public void close() { closes++; super.close(); }
        };
        var keys = new GameKeyPressService(KeyActionWhitelist.defaults(), new KeySender() {
            public void pressAndRelease(int code, int hold, int pause) { fail(); }
            public String foregroundProcessNameLowercaseWithoutExe() { return ""; }
        }, config);
        int port;
        try (var occupied = new ServerSocket(0)) {
            port = occupied.getLocalPort();
            var failed = new ApplicationRuntime(config, keys, source);
            assertThrows(RuntimeException.class, () -> failed.start(port));
            failed.close();
            assertEquals(1, source.closes);
        }
        try (var runtime = new ApplicationRuntime(config, keys, new TelemetryJsonSource(config))) {
            runtime.start(port);
            runtime.close();
        }
        try (var reopened = new ServerSocket(port)) { assertEquals(port, reopened.getLocalPort()); }
    }

    private static int freePort() throws Exception {
        try (var socket = new ServerSocket(0)) { return socket.getLocalPort(); }
    }

    private static void checkHttp(int port) throws Exception {
        var url = java.net.URI.create("http://127.0.0.1:" + port + "/api/ets2/telemetry").toURL();
        var http = (java.net.HttpURLConnection) url.openConnection(java.net.Proxy.NO_PROXY);
        http.setReadTimeout(3000);
        try { assertEquals(200, http.getResponseCode()); }
        finally { http.disconnect(); }
    }

    @Test void restartRollbackAndRecovery(@TempDir Path home) throws Exception {
        var config = AppConfig.fromProperties(home, new Properties());
        var keys = new GameKeyPressService(KeyActionWhitelist.defaults(), new KeySender() {
            public void pressAndRelease(int code, int hold, int pause) { fail(); }
            public String foregroundProcessNameLowercaseWithoutExe() { return ""; }
        }, config);
        try (var runtime = new ApplicationRuntime(config, keys, new TelemetryJsonSource(config));
             var busy = new ServerSocket(0)) {
            var maps = runtime.maps();
            assertThrows(RuntimeException.class, () -> runtime.start(busy.getLocalPort()));
            assertFalse(runtime.running());
            int first = freePort();
            runtime.rebind("127.0.0.1", first, () -> true);
            checkHttp(first);
            assertThrows(RuntimeException.class, () -> runtime.rebind("", busy.getLocalPort(), () -> fail()));
            checkHttp(first);
            int next = freePort();
            assertThrows(IllegalStateException.class, () -> runtime.rebind("", next, () -> false));
            checkHttp(first);
            runtime.rebind("", next, () -> true);
            try (var released = new ServerSocket(first)) { assertTrue(released.isBound()); }
            assertThrows(IllegalArgumentException.class, () -> runtime.rebind("0.0.0.0", next, () -> true));
            var disconnected = new java.util.concurrent.CountDownLatch(1);
            try (var client = java.net.http.HttpClient.newHttpClient()) {
                var socket = client.newWebSocketBuilder()
                        .buildAsync(java.net.URI.create("ws://127.0.0.1:" + next + "/api/ws"),
                                new java.net.http.WebSocket.Listener() {
                                    @Override public java.util.concurrent.CompletionStage<?> onClose(
                                            java.net.http.WebSocket ws, int status, String reason) {
                                        disconnected.countDown();
                                        return null;
                                    }
                                    @Override public void onError(java.net.http.WebSocket ws, Throwable error) {
                                        disconnected.countDown();
                                    }
                                }).get(5, java.util.concurrent.TimeUnit.SECONDS);
                try {
                    runtime.rebind("127.0.0.1", next, () -> true);
                    assertTrue(disconnected.await(5, java.util.concurrent.TimeUnit.SECONDS));
                } finally { socket.abort(); }
            }
            checkHttp(next);
            assertSame(maps, runtime.maps());
            assertEquals(next, config.port());
            try (var conflict = new ServerSocket()) {
                var failure = assertThrows(IllegalStateException.class, () -> runtime.rebind("", first, () -> {
                    try { conflict.bind(new java.net.InetSocketAddress("127.0.0.1", next)); }
                    catch (java.io.IOException ex) { throw new java.io.UncheckedIOException(ex); }
                    return false;
                }));
                assertTrue(failure.getSuppressed().length > 0);
                assertFalse(runtime.running());
            }
            runtime.rebind("127.0.0.1", next, () -> true);
            checkHttp(next);
        }
    }
}
