package ets2painelweb.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import ets2painelweb.config.AppConfig;
import ets2painelweb.keys.*;
import ets2painelweb.telemetry.TelemetryJsonSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.nio.file.Path;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;

class BrowserServerTest {
    @Test
    @EnabledIfSystemProperty(named = "browser", matches = "transport|performance")
    void localBrowser() throws Exception {
        var config = AppConfig.fromProperties(Path.of("."), new Properties());
        var mapper = new ObjectMapper();
        var data = (ObjectNode) mapper.readTree(config.testTelemetryFile().toFile());
        var truck = (ObjectNode) data.get("truck");
        truck.put("electricOn", true);
        var source = new TelemetryJsonSource(config) {
            long samples;
            @Override public synchronized String currentJson() {
                long now = System.currentTimeMillis();
                long tick = now / 16;
                truck.put("speed", Math.abs(tick % 180 - 90));
                data.put("testTime", tick * 16);
                data.put("samples", ++samples);
                data.put("cpu", ProcessHandle.current().info().totalCpuDuration().orElseThrow().toMillis());
                return data.toString();
            }
        };
        var sender = new KeySender() {
            public void pressAndRelease(int code, int hold, int pause) { fail("Unexpected input"); }
            public String foregroundProcessNameLowercaseWithoutExe() { return "test"; }
        };
        var keys = new GameKeyPressService(KeyActionWhitelist.defaults(), sender, config);
        var rate = new java.util.concurrent.atomic.AtomicInteger(Integer.getInteger("hz", 30));
        try (source; var server = new WebServer(config.htmlDir(), source, keys, "test", rate::get)) {
            var app = server.javalinForTests();
            app.post("/test-rate/{hz}", ctx -> {
                int hz = Integer.parseInt(ctx.pathParam("hz"));
                if (hz != 20 && hz != 30 && hz != 60) { ctx.status(400); return; }
                rate.set(hz);
                ctx.status(204);
            });
            app.start("127.0.0.1", 0);
            var child = new ProcessBuilder("node", "tools/web-test/" + System.getProperty("browser") + ".cjs",
                    "http://127.0.0.1:" + app.port()).redirectErrorStream(true).start();
            try {
                assertTrue(child.waitFor(150, TimeUnit.SECONDS));
                System.out.print(new String(child.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
                assertEquals(0, child.exitValue());
            } finally { child.destroyForcibly(); }
        }
    }
}
