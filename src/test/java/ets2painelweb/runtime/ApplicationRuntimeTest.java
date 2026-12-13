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
}
