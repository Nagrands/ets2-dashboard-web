package ets2painelweb;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class AppTest {
    @Test void overridesPreserveOtherProperties(@TempDir Path home) throws Exception {
        Files.writeString(Files.createDirectories(home.resolve("config")).resolve("app.properties"),
                "Port=25556\nKeyPressMs=123\n");
        assertEquals(25556, App.loadConfigWithCommandLineOverrides(home, List.of()).port());
        var config = App.loadConfigWithCommandLineOverrides(home, List.of("--porta=25560", "--dados-teste"));
        assertEquals(25560, config.port());
        assertTrue(config.useTestTelemetry());
        assertEquals(123, config.keyPressMs());
        assertFalse(config.keysAnyWindow());
    }
}
