package ets2painelweb.setup;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static ets2painelweb.setup.ReleaseCheck.Status.*;
import static org.junit.jupiter.api.Assertions.*;

class ReleaseCheckTest {
    @Test void comparesNumericVersionsLikeTheWindowsBuild() {
        assertEquals(AVAILABLE, ReleaseCheck.compare("5.9.9", "v5.10.0").status());
        assertEquals(AVAILABLE, ReleaseCheck.compare("5.0.0", "5.0.1+build").status());
        assertEquals(CURRENT, ReleaseCheck.compare("5.0.0", "v5.0.0-rc.1").status());
        assertEquals(CURRENT, ReleaseCheck.compare("6.0.0", "v5.10.0").status());
        assertEquals(UNKNOWN_VERSION, ReleaseCheck.compare("dev", "v6.0.0").status());
        assertEquals(UNKNOWN_VERSION, ReleaseCheck.compare("5.0.0", "nightly").status());
    }

    @Test void readsPublishedReleaseAndHandlesApiErrors() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var body = new AtomicReference<>("{\"tag_name\":\"v5.1.0\",\"html_url\":\"https://example.org\"}");
        server.createContext("/latest", exchange -> {
            try (exchange) {
                byte[] data = body.get().getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(data.length == 0 ? 403 : 200, data.length);
                exchange.getResponseBody().write(data);
            }
        });
        server.start();
        try {
            var uri = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/latest");
            assertEquals(new ReleaseCheck.Result(AVAILABLE, "5.1.0"), ReleaseCheck.request(uri, "5.0.0"));
            for (String invalid : new String[]{"{}", "{\"tag_name\":\"v6.0.0\",\"draft\":true}",
                    "{\"tag_name\":\"v6.0.0\",\"prerelease\":true}", ""}) {
                body.set(invalid);
                assertEquals(FAILED, ReleaseCheck.request(uri, "5.0.0").status());
            }
        } finally {
            server.stop(0);
        }
    }
}
