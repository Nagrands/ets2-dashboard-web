package ets2painelweb.catalog;

import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class PanelHealthTest {
    @Test void bundledResourcesResolve() {
        var report = PanelHealth.scan(Path.of("html"));
        assertTrue(report.problems().isEmpty(), report::toString);
        assertEquals(PanelCatalog.read(Path.of("html")).size(), report.ready());
    }

    @Test void brokenFilesRemainInTotal(@TempDir Path root) throws Exception {
        Files.writeString(root.resolve("dashboard-host.html"), "");
        Path skin = Files.createDirectories(root.resolve("skins/sample"));
        Files.writeString(skin.resolve("config.json"), "{\"config\":{\"name\":\"sample\"}}");
        Files.writeString(skin.resolve("dashboard.js"), "import './model.js'");
        Files.writeString(skin.resolve("dashboard.html"), "<img src='icon.svg'>");
        Files.writeString(skin.resolve("dashboard.css"), "");
        Files.createFile(skin.resolve("dashboard.jpg"));
        Files.createFile(skin.resolve("dashboard.en.jpg"));
        Files.writeString(Files.createDirectories(root.resolve("skins/bad")).resolve("config.json"), "{");
        var report = PanelHealth.scan(root);
        assertEquals(2, report.total());
        assertEquals(0, report.ready());
        assertEquals(3, report.problems().size());
        Files.writeString(skin.resolve("model.js"), "");
        Files.writeString(skin.resolve("icon.svg"), "<svg/>");
        assertEquals(1, PanelHealth.scan(root).ready());
    }
}
