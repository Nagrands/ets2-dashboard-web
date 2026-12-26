package ets2painelweb.setup;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

import static ets2painelweb.setup.DesktopShortcut.Result.*;
import static org.junit.jupiter.api.Assertions.*;

class DesktopShortcutTest {
    @TempDir Path temp;

    @Test void asksOncePerProfileEvenAfterDeclining() {
        for (boolean answer : new boolean[]{false, true}) {
            AtomicBoolean offered = new AtomicBoolean();
            BooleanSupplier claim = () -> !offered.getAndSet(true);
            assertEquals(answer, DesktopShortcut.acceptOffer(claim, () -> answer));
            assertFalse(DesktopShortcut.acceptOffer(claim, () -> fail("Repeated offer")));
        }
        assertFalse(DesktopShortcut.acceptOffer(() -> { throw new SecurityException(); },
                () -> fail("Cannot remember refusal")));
    }

    private Path launcher(String directory) throws IOException {
        return Files.createFile(Files.createDirectory(temp.resolve(directory)).resolve("ets2-dashboard-web.exe"));
    }

    @Test void requiresExistingAbsolutePackagedExecutable() throws IOException {
        Path exe = launcher("Игры и приложения '1'");
        assertEquals(exe, WindowsStartup.packagedLauncher(exe.toString()));
        assertNull(WindowsStartup.packagedLauncher(exe.getFileName().toString()));
        assertNull(WindowsStartup.packagedLauncher(Files.createFile(temp.resolve("java.exe")).toString()));
        assertNull(WindowsStartup.packagedLauncher(null));
        Files.delete(exe);
        assertEquals(FAILED, DesktopShortcut.create(exe, temp));
    }

    @Test @EnabledOnOs(OS.WINDOWS)
    void createsRepairsAndRestoresOneRealShortcut() throws IOException {
        Path desktop = Files.createDirectory(temp.resolve("Рабочий стол"));
        Path exe = launcher("Игры и приложения '1'");
        Path link = desktop.resolve("ETS2 Dashboard Web.lnk");
        assertEquals(CREATED, DesktopShortcut.create(exe, desktop));
        byte[] original = Files.readAllBytes(link);
        assertEquals(CURRENT, DesktopShortcut.create(exe, desktop));
        assertArrayEquals(original, Files.readAllBytes(link));
        Files.delete(exe);
        Path moved = launcher("Новая версия");
        assertEquals(UPDATED, DesktopShortcut.create(moved, desktop));
        assertEquals(CURRENT, DesktopShortcut.create(moved, desktop));
        try (var files = Files.list(desktop)) {
            assertEquals(java.util.List.of(link), files.toList());
        }
        Files.delete(link);
        assertEquals(CREATED, DesktopShortcut.create(moved, desktop));
        Files.writeString(link, "unrelated file");
        assertNotEquals(UPDATED, DesktopShortcut.create(moved, desktop));
        assertEquals("unrelated file", Files.readString(link));
    }
}
