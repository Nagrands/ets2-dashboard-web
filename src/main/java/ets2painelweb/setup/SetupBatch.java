package ets2painelweb.setup;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.function.BooleanSupplier;

import static ets2painelweb.Language.tr;
import static ets2painelweb.setup.PluginInstaller.*;

/** At most two game installs and one LAN rule per explicit confirmation. */
final class SetupBatch {
    interface Elevation { int run(String script) throws IOException; }
    private final Path source;
    private final Elevation elevate;
    private record Step(int slot, String script, BooleanSupplier verify) {}
    private final List<Step> commands = new ArrayList<>();
    private final List<String> failures = new ArrayList<>();

    SetupBatch(Path source, Elevation elevate) {
        this.source = source;
        this.elevate = elevate;
    }

    void plugin(Game game, Path folder) {
        Path target = pluginDllInsideGame(folder);
        if (!GamePlugins.matches(game, folder)) {
            failures.add(tr("Проверьте папку игры", "Check game folder"));
            return;
        }
        try {
            if (!Files.isRegularFile(source)) throw new IOException(tr("Нет DLL в комплекте", "Bundled DLL missing"));
            if (Files.isRegularFile(target) && Files.mismatch(source,target)==-1) {
                failures.add(null);
                return;
            }
            if (Files.exists(target) && gameRunning(folder,game)) {
                failures.add(tr("Закройте игру перед заменой DLL.", "Close the game before replacing the DLL."));
                return;
            }
            if (Files.isSymbolicLink(target)) throw new IOException(tr("DLL является ссылкой", "DLL is a symlink"));
            try {
                Files.createDirectories(target.getParent());
                Path temp = Files.createTempFile(target.getParent(), "ets2-", ".tmp");
                try {
                    Files.copy(source,temp,StandardCopyOption.REPLACE_EXISTING);
                    Files.move(temp,target,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
                } finally { Files.deleteIfExists(temp); }
            } catch (AccessDeniedException denied) {
                queue(copyScript(source,target), () -> new PluginInstaller(source).isUpToDateOrGameNotOwned(folder.toString()));
                return;
            }
            failures.add(Files.mismatch(source,target)==-1 ? null : verificationError());
        } catch (IOException e) {
            failures.add(tr("Ошибка копирования. Закройте игру и проверьте файл. ",
                    "Copy failed. Close the game and check the file. ") + e.getMessage());
        }
    }

    private static boolean gameRunning(Path folder, Game game) {
        Path exe = GamePlugins.executable(game,folder).toAbsolutePath().normalize();
        try (var processes = ProcessHandle.allProcesses()) {
            return processes.anyMatch(p -> p.info().command().map(name -> name.equalsIgnoreCase(exe.toString())).orElse(false));
        }
    }

    // Pass paths as data, including apostrophes, PowerShell smart quotes and spaces.
    private static String path(Path value) {
        String data = Base64.getEncoder().encodeToString(value.toAbsolutePath().toString().getBytes(StandardCharsets.UTF_8));
        return "[Text.Encoding]::UTF8.GetString([Convert]::FromBase64String('" + data + "'))";
    }

    static String copyScript(Path source, Path target) {
        return "$src=" + path(source) + ";$dst=" + path(target) + ";"
                + """
                $dir=[IO.Path]::GetDirectoryName($dst)
                [void][IO.Directory]::CreateDirectory($dir)
                $tmp=[IO.Path]::Combine($dir,[IO.Path]::GetRandomFileName())
                [IO.File]::Copy($src,$tmp,$false)
                try {
                    if ([IO.File]::Exists($dst)) { [IO.File]::Replace($tmp,$dst,[System.Management.Automation.Language.NullString]::Value) }
                    else { [IO.File]::Move($tmp,$dst) }
                } finally { if ([IO.File]::Exists($tmp)) { [IO.File]::Delete($tmp) } }
                """;
    }

    void firewall(LocalSubnetFirewallRule rule) {
        queue(rule.createScript(), rule::exists);
    }

    private static String verificationError() {
        return tr("Изменения не подтверждены", "Changes could not be verified");
    }

    private void queue(String command, BooleanSupplier check) {
        commands.add(new Step(failures.size(), command, check));
        failures.add(null);
    }

    // The marker distinguishes a completed batch from a PowerShell startup error.
    // Each operation has its own byte in the exit status. No writable script/report file.
    static final int COMPLETE = 0x40000000;
    List<String> run() {
        if (commands.isEmpty()) return failures;
        if (commands.size()>3) throw new IllegalStateException();
        StringBuilder script = new StringBuilder("$ErrorActionPreference='Stop';$result=1073741824\n");
        for (int i=0;i<commands.size();i++) {
            script.append("try {\n").append(commands.get(i).script()).append("\n} catch {\n")
                    .append("$code=$_.Exception.GetBaseException().HResult -band 65535\n")
                    .append("if ($code -lt 1 -or $code -gt 254) { $code=255 }\n")
                    .append("$result=$result -bor ($code -shl ").append(i*8).append(")\n}\n");
        }
        try {
            int result = elevate.run(script.append("exit $result").toString());
            for (int i=0;i<commands.size();i++) {
                String error = (result & 0xff000000)==COMPLETE ? reason((result >>> (8*i)) & 255)
                        : result==1223 ? tr("Запрос прав отменён", "Elevation cancelled")
                        : tr("Ошибка запуска настройки, код ", "Setup launch failed, code ") + result;
                Step step = commands.get(i);
                if (error==null && !step.verify().getAsBoolean()) error=verificationError();
                failures.set(step.slot(),error);
            }
        } catch (IOException e) {
            for (Step step : commands) failures.set(step.slot(),e.toString());
        }
        return failures;
    }

    private static String reason(int code) {
        return switch (code) {
            case 0 -> null;
            case 5 -> tr("Отказано в доступе. Проверьте права и политики Windows.",
                    "Access denied. Check permissions and Windows policies.");
            case 32,33 -> tr("Файл занят. Закройте игру и повторите.", "File locked. Close the game and retry.");
            case 255 -> tr("Ошибка выполнения операции Windows", "Windows operation failed");
            default -> tr("Ошибка Windows, код ", "Windows error, code ") + code;
        };
    }

    static int elevate(String script) throws IOException {
        String encoded = Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));
        String launcher = """
                $ErrorActionPreference='Stop'
                try {
                    $p=Start-Process -FilePath (Join-Path $PSHOME 'powershell.exe') -Verb RunAs -WindowStyle Hidden -Wait -PassThru -ArgumentList '-NoProfile -NonInteractive -EncodedCommand %s'
                    exit $p.ExitCode
                } catch {
                    $errorCause=$_.Exception.GetBaseException()
                    if ($errorCause.NativeErrorCode) { exit $errorCause.NativeErrorCode }
                    exit 1
                }
                """.formatted(encoded);
        return powershell(launcher);
    }

    static int powershell(String script) throws IOException {
        String exe=Path.of(System.getenv().getOrDefault("SystemRoot","C:\\Windows"),
                "System32","WindowsPowerShell","v1.0","powershell.exe").toString();
        return WindowsCommandRunner.runAndCaptureOutput(List.of(exe,"-NoProfile","-NonInteractive",
                "-Command",script)).exitCode();
    }
}
