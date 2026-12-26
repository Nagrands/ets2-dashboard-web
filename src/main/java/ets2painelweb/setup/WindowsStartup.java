package ets2painelweb.setup;

import com.sun.jna.Platform;
import com.sun.jna.platform.win32.Advapi32Util;

import java.nio.file.Files;
import java.nio.file.Path;

import static com.sun.jna.platform.win32.WinReg.HKEY_CURRENT_USER;

/** One opt-in Run value for the packaged application in the current user's profile. */
public final class WindowsStartup {
    private static final String RUN = "Software\\Microsoft\\Windows\\CurrentVersion\\Run";
    private static final String VALUE = "ETS2 Dashboard Web";
    private static final String EXE = "ets2-dashboard-web.exe";

    public enum Status { UNAVAILABLE, PATH_TOO_LONG, OFF, ON, OTHER_PATH, CONFLICT, ERROR }

    interface Registry {
        String read();
        void write(String command);
        void remove();
    }

    private final Registry registry;
    private final String command;

    WindowsStartup(Registry registry, Path launcher) {
        this.registry = registry;
        command = launcher == null ? null : "\"" + launcher + "\"";
    }

    static Path currentLauncher() {
        return Platform.isWindows() ? packagedLauncher(System.getProperty("jpackage.app-path")) : null;
    }

    static Path packagedLauncher(String path) {
        if (path == null || path.isBlank()) return null;
        try {
            Path exe = Path.of(path);
            return exe.isAbsolute() && EXE.equalsIgnoreCase(exe.getFileName().toString())
                    && Files.isRegularFile(exe) ? exe : null;
        } catch (java.nio.file.InvalidPathException | SecurityException e) {
            return null;
        }
    }

    public static WindowsStartup currentUser() {
        return new WindowsStartup(new Registry() {
            public String read() {
                return Advapi32Util.registryValueExists(HKEY_CURRENT_USER, RUN, VALUE)
                        ? Advapi32Util.registryGetStringValue(HKEY_CURRENT_USER, RUN, VALUE) : null;
            }

            public void write(String command) {
                if (!Advapi32Util.registryKeyExists(HKEY_CURRENT_USER, RUN))
                    Advapi32Util.registryCreateKey(HKEY_CURRENT_USER, RUN);
                Advapi32Util.registrySetStringValue(HKEY_CURRENT_USER, RUN, VALUE, command);
            }

            public void remove() {
                Advapi32Util.registryDeleteValue(HKEY_CURRENT_USER, RUN, VALUE);
            }
        }, currentLauncher());
    }

    public Status status() {
        if (command == null) return Status.UNAVAILABLE;
        if (command.length() > 260) return Status.PATH_TOO_LONG;
        try {
            String saved = registry.read();
            if (saved == null) return Status.OFF;
            if (command.equalsIgnoreCase(saved)) return Status.ON;
            if (saved.matches("(?i)\"[A-Z]:\\\\[^\"\\r\\n]*\\\\ets2-dashboard-web\\.exe\"")) return Status.OTHER_PATH;
            return Status.CONFLICT;
        } catch (RuntimeException | LinkageError e) {
            return Status.ERROR;
        }
    }

    public Status setEnabled(boolean enabled) {
        Status before = status();
        try {
            if (enabled && (before == Status.OFF || before == Status.OTHER_PATH)) registry.write(command);
            else if (!enabled && before == Status.ON) registry.remove();
            else return before;
            return status();
        } catch (RuntimeException | LinkageError e) {
            return Status.ERROR;
        }
    }
}
