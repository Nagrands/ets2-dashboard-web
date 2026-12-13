package ets2painelweb.ui;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class NetworkDiagnosticsTest {
    @Test void checksOnlyTheLocalCatalogAndDoesNotFollowRedirects() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/";
        try {
            server.start();
            server.createContext("/config.json", exchange -> {
                byte[] body = "{\"skins\":[{},{}]}".getBytes(StandardCharsets.UTF_8);
                try (exchange) {
                    exchange.sendResponseHeaders(200, body.length);
                    exchange.getResponseBody().write(body);
                }
            });
            assertEquals(2, NetworkDiagnostics.panelCount(url));
            server.removeContext("/config.json");
            assertEquals(-1, NetworkDiagnostics.panelCount(url));
            server.createContext("/config.json", exchange -> {
                try (exchange) {
                    exchange.getResponseHeaders().set("Location", url + "config.json");
                    exchange.sendResponseHeaders(302, -1);
                }
            });
            assertEquals(-1, NetworkDiagnostics.panelCount(url));
        } finally {
            server.stop(0);
        }
        assertThrows(IOException.class, () -> NetworkDiagnostics.panelCount(url));
    }
}
