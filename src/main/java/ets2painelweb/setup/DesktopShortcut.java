package ets2painelweb.setup;

import com.sun.jna.platform.win32.Advapi32Util;

import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import static com.sun.jna.platform.win32.WinReg.HKEY_CURRENT_USER;

/** The prompt belongs to the Windows profile, even when the application folder moves. */
public final class DesktopShortcut {
    private static final String KEY = "Software\\ETS2 Dashboard Web";
    private static final String OFFERED = "DesktopShortcutOffered";

    public enum Result { CREATED, UPDATED, CURRENT, CONFLICT, FAILED }

    private DesktopShortcut() {}

    public static boolean available() {
        return WindowsStartup.currentLauncher() != null;
    }

    public static boolean acceptOffer(BooleanSupplier confirm) {
        if (!available()) return false;
        return acceptOffer(() -> {
            if (Advapi32Util.registryKeyExists(HKEY_CURRENT_USER, KEY)
                    && Advapi32Util.registryValueExists(HKEY_CURRENT_USER, KEY, OFFERED)) return false;
            Advapi32Util.registryCreateKey(HKEY_CURRENT_USER, "Software", "ETS2 Dashboard Web");
            Advapi32Util.registrySetIntValue(HKEY_CURRENT_USER, KEY, OFFERED, 1);
            return true;
        }, confirm);
    }

    static boolean acceptOffer(BooleanSupplier claim, BooleanSupplier confirm) {
        try {
            if (!claim.getAsBoolean()) return false;
        } catch (RuntimeException | LinkageError e) {
            // If we cannot remember a refusal, leave creation to Settings.
            return false;
        }
        return confirm.getAsBoolean();
    }

    public static Result create() {
        return create(WindowsStartup.currentLauncher(), null);
    }

    // Pass paths as data. WScript.Shell reads the existing link without launching it.
    private static final String SCRIPT = """
            $ErrorActionPreference = 'Stop'
            $desktop = $env:ETS_SHORTCUT_FOLDER
            if (!$desktop) { $desktop = [Environment]::GetFolderPath('DesktopDirectory') }
            if (!$desktop) { exit 1 }
            $exe = $env:ETS_SHORTCUT_EXE
            $link = Join-Path $desktop 'ETS2 Dashboard Web.lnk'
            $marker = 'ETS2 Dashboard Web (ets2-dashboard-web.exe)'
            $shell = New-Object -ComObject WScript.Shell
            $exists = Test-Path -LiteralPath $link
            if ($exists) {
                $item = Get-Item -LiteralPath $link -Force
                if ($item.Attributes -band [IO.FileAttributes]::ReparsePoint) { exit 13 }
                $old = $shell.CreateShortcut($link)
                if ($old.Description -cne $marker -or $old.Arguments -or
                    [IO.Path]::GetFileName($old.TargetPath) -ine [IO.Path]::GetFileName($exe)) { exit 13 }
                if ($old.TargetPath -ieq $exe -and $old.WorkingDirectory -ieq [IO.Path]::GetDirectoryName($exe)) { exit 12 }
            }
            $temp = Join-Path $desktop ([guid]::NewGuid().ToString() + '.lnk')
            try {
                $new = $shell.CreateShortcut($temp)
                $new.TargetPath = $exe
                $new.WorkingDirectory = [IO.Path]::GetDirectoryName($exe)
                $new.Description = $marker
                $new.Save()
                $check = $shell.CreateShortcut($temp)
                if ($check.TargetPath -ine $exe -or $check.Description -cne $marker) { exit 1 }
                if ($exists) {
                    [IO.File]::Replace($temp, $link, [System.Management.Automation.Language.NullString]::Value)
                    exit 11
                }
                [IO.File]::Move($temp, $link)
                exit 10
            } finally {
                [IO.File]::Delete($temp)
            }
            """;

    static Result create(Path exe, Path folder) {
        if (exe == null || WindowsStartup.packagedLauncher(exe.toString()) == null) return Result.FAILED;
        try {
            Path powershell = Path.of(System.getenv("SystemRoot"), "System32", "WindowsPowerShell",
                    "v1.0", "powershell.exe");
            ProcessBuilder builder = new ProcessBuilder(powershell.toString(), "-NoProfile", "-NonInteractive",
                    "-WindowStyle", "Hidden", "-Command", SCRIPT)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD);
            builder.environment().put("ETS_SHORTCUT_EXE", exe.toString());
            builder.environment().put("ETS_SHORTCUT_FOLDER", folder == null ? "" : folder.toString());
            Process process = builder.start();
            try {
                if (!process.waitFor(20, TimeUnit.SECONDS)) return Result.FAILED;
                return switch (process.exitValue()) {
                    case 10 -> Result.CREATED;
                    case 11 -> Result.UPDATED;
                    case 12 -> Result.CURRENT;
                    case 13 -> Result.CONFLICT;
                    default -> Result.FAILED;
                };
            } finally {
                if (process.isAlive()) process.destroyForcibly();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Result.FAILED;
        } catch (IOException | RuntimeException e) {
            return Result.FAILED;
        }
    }
}
