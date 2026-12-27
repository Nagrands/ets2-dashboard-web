package ets2painelweb.ui;

import ets2painelweb.config.PersistedSettings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import javax.swing.*;
import static org.junit.jupiter.api.Assertions.*;

class NetworkEditorTest {
    @Test void limitsAndModes() throws Exception {
        for (String invalid : new String[]{"", "0", "65536", "-1", "80.5", "999999999999"})
            assertEquals(-1, NetworkEditor.parsePort(invalid));
        assertEquals(1, NetworkEditor.parsePort("1"));
        assertEquals(65535, NetworkEditor.parsePort("65535"));
        SwingUtilities.invokeAndWait(() -> {
            var adapters = new JComboBox<Ipv4NetworkInterface>();
            var editor = new NetworkEditor(adapters, () -> {}, () -> {}, () -> {});
            var list = Ipv4NetworkInterface.listActiveLocalNetworkFirst();
            editor.reset("", 25555, list);
            assertEquals("", editor.host());
            assertTrue(adapters.isEnabled());
            editor.reset("127.0.0.1", 8080, list);
            assertEquals("127.0.0.1", editor.host());
            assertFalse(adapters.isEnabled());
            editor.busy(true);
            assertFalse(editor.ip.isEnabled());
        });
    }

    @Test void preservesLegacySettings(@TempDir Path home) throws Exception {
        var file = home.resolve("settings.json");
        Files.writeString(file, "{\"theme\":\"light\",\"other\":1}");
        var prefs = PersistedSettings.load(file);
        assertNull(prefs.tcpPort);
        assertEquals("", prefs.bindIp);
        assertTrue(prefs.update(d -> { d.bindIp = "127.0.0.1"; d.tcpPort = 8080; }));
        var saved = PersistedSettings.load(file);
        assertEquals("light", saved.theme);
        assertEquals(8080, saved.tcpPort);
        assertEquals("127.0.0.1", saved.bindIp);
        assertTrue(Files.readString(file).contains("other"));
    }
}
