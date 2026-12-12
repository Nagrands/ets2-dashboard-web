package ets2painelweb.setup;

import static ets2painelweb.Language.tr;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.List;

public final class LocalSubnetFirewallRule {

    private static final Logger LOG = LoggerFactory.getLogger(LocalSubnetFirewallRule.class);

    private final int port;

    public LocalSubnetFirewallRule(int port) {
        this.port = port;
    }

    public String ruleName() {
        return "ETS2 PAINEL WEB (PORT " + port + ")";
    }

    public boolean exists() {
        try {
            WindowsCommandRunner.CommandResult result = WindowsCommandRunner.runAndCaptureOutput(
                    List.of("netsh", "advfirewall", "firewall", "show", "rule", "name=" + ruleName()));
            return result.exitCode() == 0 && result.output().contains(String.valueOf(port));
        } catch (IOException e) {
            LOG.warn(tr("Ошибка проверки брандмауэра: {}", "Firewall check failed: {}"), e.getMessage());
            return false;
        }
    }

    public void createAsAdministrator() throws IOException {
        LOG.info(tr("Создание правила брандмауэра '{}'", "Creating firewall rule '{}'"), ruleName());
        int exitCode = WindowsCommandRunner.runAsAdministratorWithUacPromptAndWait("netsh.exe", List.of(
                "advfirewall", "firewall", "add", "rule",
                "name=\"" + ruleName() + "\"", "dir=in", "action=allow", "protocol=TCP",
                "localport=" + port, "remoteip=localsubnet"));
        if (exitCode != 0)
            throw new IOException(tr("Ошибка настройки брандмауэра Windows (код ", "Windows Firewall setup failed (code ") + exitCode + ").\n"
                    + tr("Если используется другой брандмауэр, откройте TCP-порт ", "If using another firewall, open TCP port ") + port + tr(" вручную.", " manually."));
    }

    public void deleteAsAdministrator() throws IOException {
        LOG.info(tr("Удаление правила брандмауэра '{}'", "Deleting firewall rule '{}'"), ruleName());
        int exitCode = WindowsCommandRunner.runAsAdministratorWithUacPromptAndWait("netsh.exe", List.of(
                "advfirewall", "firewall", "delete", "rule", "name=\"" + ruleName() + "\""));
        if (exitCode != 0)
            throw new IOException(tr("Не удалось удалить правило брандмауэра (код ", "Could not delete firewall rule (code ") + exitCode + ").");
    }
}
