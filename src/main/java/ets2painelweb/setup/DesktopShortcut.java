package ets2painelweb.setup;

import com.sun.jna.platform.win32.Advapi32Util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Base64;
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

    // Pass paths as data. IShellLinkW keeps Unicode paths intact regardless of the Windows ANSI code page.
    private static final String SCRIPT = """
            $ErrorActionPreference = 'Stop'
            $ProgressPreference = 'SilentlyContinue'
            trap { [Console]::WriteLine($_.Exception.Message); exit 20 }
            $desktop = $env:ETS_SHORTCUT_FOLDER
            if (!$desktop) { $desktop = [Environment]::GetFolderPath('DesktopDirectory') }
            if (!$desktop) { exit 1 }
            $exe = $env:ETS_SHORTCUT_EXE
            $link = Join-Path $desktop 'ETS2 Dashboard Web.lnk'
            $marker = 'ETS2 Dashboard Web (ets2-dashboard-web.exe)'
            Add-Type -TypeDefinition @'
            using System;
            using System.Runtime.InteropServices;
            using System.Runtime.InteropServices.ComTypes;
            using System.Text;

            [ComImport, Guid("00021401-0000-0000-C000-000000000046")]
            class ShellLink {}
            [ComImport, Guid("000214F9-0000-0000-C000-000000000046"), InterfaceType(ComInterfaceType.InterfaceIsIUnknown)]
            interface IShellLinkW {
                void GetPath([Out, MarshalAs(UnmanagedType.LPWStr)] StringBuilder value, int size, IntPtr data, int flags);
                void GetIDList(out IntPtr list);
                void SetIDList(IntPtr list);
                void GetDescription([Out, MarshalAs(UnmanagedType.LPWStr)] StringBuilder value, int size);
                void SetDescription([MarshalAs(UnmanagedType.LPWStr)] string value);
                void GetWorkingDirectory([Out, MarshalAs(UnmanagedType.LPWStr)] StringBuilder value, int size);
                void SetWorkingDirectory([MarshalAs(UnmanagedType.LPWStr)] string value);
                void GetArguments([Out, MarshalAs(UnmanagedType.LPWStr)] StringBuilder value, int size);
                void SetArguments([MarshalAs(UnmanagedType.LPWStr)] string value);
                void GetHotkey(out short key);
                void SetHotkey(short key);
                void GetShowCmd(out int command);
                void SetShowCmd(int command);
                void GetIconLocation(IntPtr path, int size, out int index);
                void SetIconLocation(IntPtr path, int index);
                void SetRelativePath(IntPtr path, int reserved);
                void Resolve(IntPtr window, int flags);
                void SetPath([MarshalAs(UnmanagedType.LPWStr)] string value);
            }
            public class Shortcut {
                public string TargetPath, Description, WorkingDirectory, Arguments;
                public static Shortcut Read(string path) {
                    var link = (IShellLinkW)new ShellLink();
                    try {
                        ((IPersistFile)link).Load(path, 0);
                        var result = new Shortcut();
                        var buffer = new StringBuilder(32768);
                        link.GetPath(buffer, buffer.Capacity, IntPtr.Zero, 0);
                        result.TargetPath = buffer.ToString();
                        link.GetDescription(buffer, buffer.Capacity);
                        result.Description = buffer.ToString();
                        link.GetWorkingDirectory(buffer, buffer.Capacity);
                        result.WorkingDirectory = buffer.ToString();
                        link.GetArguments(buffer, buffer.Capacity);
                        result.Arguments = buffer.ToString();
                        return result;
                    } finally { Marshal.ReleaseComObject(link); }
                }
                public static void Write(string path, string exe, string marker) {
                    var link = (IShellLinkW)new ShellLink();
                    try {
                        link.SetPath(exe);
                        link.SetWorkingDirectory(System.IO.Path.GetDirectoryName(exe));
                        link.SetDescription(marker);
                        ((IPersistFile)link).Save(path, true);
                    } finally { Marshal.ReleaseComObject(link); }
                }
            }
            '@
            $exists = Test-Path -LiteralPath $link
            if ($exists) {
                $item = Get-Item -LiteralPath $link -Force
                if ($item.Attributes -band [IO.FileAttributes]::ReparsePoint) { exit 13 }
                $old = [Shortcut]::Read($link)
                if ($old.Description -cne $marker -or $old.Arguments -or
                    [IO.Path]::GetFileName($old.TargetPath) -ine [IO.Path]::GetFileName($exe)) { exit 13 }
                if ($old.TargetPath -ieq $exe -and $old.WorkingDirectory -ieq [IO.Path]::GetDirectoryName($exe)) { exit 12 }
            }
            $temp = Join-Path $desktop ([guid]::NewGuid().ToString() + '.lnk')
            try {
                [Shortcut]::Write($temp, $exe, $marker)
                $check = [Shortcut]::Read($temp)
                if ($check.TargetPath -ine $exe) { exit 21 }
                if ($check.Description -cne $marker) { exit 22 }
                if ($exists) {
                    [IO.File]::Replace($temp, $link, [System.Management.Automation.Language.NullString]::Value)
                } else {
                    [IO.File]::Move($temp, $link)
                }
            } finally {
                if ([IO.File]::Exists($temp)) { [IO.File]::Delete($temp) }
            }
            if ($exists) { exit 11 }
            exit 10
            """;

    static Result create(Path exe, Path folder) {
        if (exe == null || WindowsStartup.packagedLauncher(exe.toString()) == null) return Result.FAILED;
        try {
            Path powershell = Path.of(System.getenv("SystemRoot"), "System32", "WindowsPowerShell",
                    "v1.0", "powershell.exe");
            ProcessBuilder builder = new ProcessBuilder(powershell.toString(), "-NoProfile", "-NonInteractive",
                    "-WindowStyle", "Hidden", "-EncodedCommand",
                    Base64.getEncoder().encodeToString(SCRIPT.getBytes(StandardCharsets.UTF_16LE)))
                    .redirectErrorStream(true);
            if (folder == null) builder.redirectOutput(ProcessBuilder.Redirect.DISCARD);
            // Shell links expand 8.3 aliases (e.g. RUNNER~1) when read back.
            // Compare against the same long path even when TEMP uses a short name.
            builder.environment().put("ETS_SHORTCUT_EXE", exe.toRealPath().toString());
            builder.environment().put("ETS_SHORTCUT_FOLDER", folder == null ? "" : folder.toRealPath().toString());
            Process process = builder.start();
            try {
                if (!process.waitFor(20, TimeUnit.SECONDS)) return Result.FAILED;
                return switch (process.exitValue()) {
                    case 10 -> Result.CREATED;
                    case 11 -> Result.UPDATED;
                    case 12 -> Result.CURRENT;
                    case 13 -> Result.CONFLICT;
                    default -> {
                        if (folder != null) {
                            String details = new String(process.getInputStream().readNBytes(4096), StandardCharsets.UTF_8);
                            System.err.println("Shortcut exit " + process.exitValue() + " " + details);
                        }
                        yield Result.FAILED;
                    }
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
