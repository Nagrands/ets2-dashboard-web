package ets2painelweb.setup;

import static ets2painelweb.Language.tr;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

public final class WindowsCommandRunner {

    private static final Logger LOG = LoggerFactory.getLogger(WindowsCommandRunner.class);

    public static final int EXIT_CODE_WHEN_USER_DENIED_UAC = -1;

    public record CommandResult(int exitCode, String output) {}

    private WindowsCommandRunner() {}

    public static CommandResult runAndCaptureOutput(List<String> command) throws IOException {
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        try {
            if (!process.waitFor(60, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                throw new IOException(tr("Истекло время ожидания: ", "Timed out: ") + command);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException(e);
        }
        return new CommandResult(process.exitValue(), output);
    }

    public static int runAsAdministratorWithUacPromptAndWait(String executable, List<String> arguments) throws IOException {
        List<String> quotedArguments = new ArrayList<>();
        for (String argument : arguments) quotedArguments.add(quoteForPowerShell(argument));
        String script = "try { $p = Start-Process -FilePath " + quoteForPowerShell(executable)
                + (quotedArguments.isEmpty() ? "" : " -ArgumentList " + String.join(",", quotedArguments))
                + " -Verb RunAs -WindowStyle Hidden -Wait -PassThru; exit $p.ExitCode } catch { exit "
                + EXIT_CODE_WHEN_USER_DENIED_UAC + " }";
        LOG.info(tr("Запуск от администратора: {} {}", "Running as administrator: {} {}"), executable, arguments);
        CommandResult result = runAndCaptureOutput(List.of("powershell.exe", "-NoProfile", "-NonInteractive",
                "-ExecutionPolicy", "Bypass", "-Command", script));
        return result.exitCode();
    }

    static String quoteForPowerShell(String text) {
        return "'" + text.replace("'", "''") + "'";
    }
}
