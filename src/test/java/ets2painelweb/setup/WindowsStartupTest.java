package ets2painelweb.setup;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static ets2painelweb.setup.WindowsStartup.Status.*;
import static org.junit.jupiter.api.Assertions.*;

class WindowsStartupTest {
    static final class FakeRegistry implements WindowsStartup.Registry {
        String command;
        boolean denied;
        @Override public String read() { return command; }
        @Override public void write(String value) {
            if (denied) throw new SecurityException();
            command = value;
        }
        @Override public void remove() { command = null; }
    }

    @Test void quotesLauncherAndRemovesOnlyThisCopy() {
        var registry = new FakeRegistry();
        Path launcher = Path.of("C:\\Игры и приложения\\ets2-dashboard-web.exe");
        var startup = new WindowsStartup(registry, launcher);
        assertEquals(OFF, startup.status());
        assertEquals(ON, startup.setEnabled(true));
        assertEquals("\"" + launcher + "\"", registry.command);
        assertEquals(OFF, startup.setEnabled(false));
        assertNull(registry.command);
        registry.command = "\"D:\\Games\\ets2-dashboard-web.exe\"";
        assertEquals(OTHER_PATH, startup.setEnabled(false));
        assertEquals(ON, startup.setEnabled(true));
        assertEquals("\"" + launcher + "\"", registry.command);
        registry.command = "some other entry";
        assertEquals(CONFLICT, startup.setEnabled(true));
        assertEquals(CONFLICT, startup.setEnabled(false));
        assertEquals("some other entry", registry.command);
    }

    @Test void missingLauncherLongPathAndDeniedAccessLeaveRegistryAlone() {
        var registry = new FakeRegistry();
        assertEquals(UNAVAILABLE, new WindowsStartup(registry, null).setEnabled(true));
        assertEquals(PATH_TOO_LONG, new WindowsStartup(registry, Path.of("a".repeat(260))).setEnabled(true));
        registry.denied = true;
        var startup = new WindowsStartup(registry, Path.of("ets2-dashboard-web.exe"));
        assertEquals(ERROR, startup.setEnabled(true));
        assertEquals(OFF, startup.status());
        assertNull(registry.command);
    }
}
