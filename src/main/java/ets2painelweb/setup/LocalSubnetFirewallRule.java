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

    private String lookup() {
        return """
                $ErrorActionPreference='Stop'
                $policy=New-Object -ComObject HNetCfg.FwPolicy2
                $name='%s'
                $rules=@($policy.Rules | Where-Object { $_.Name -eq $name })
                $valid=@($rules | Where-Object {
                    $_.Enabled -and $_.Direction -eq 1 -and $_.Action -eq 1 -and
                    $_.Protocol -eq 6 -and $_.LocalPorts -eq '%d' -and $_.RemoteAddresses -eq 'LocalSubnet'
                })
                """.formatted(ruleName(),port);
    }

    public boolean exists() {
        try {
            return SetupBatch.powershell(lookup()+"if ($valid.Count -gt 0) { exit 0 } else { exit 2 }") == 0;
        } catch (IOException e) {
            LOG.warn(tr("Ошибка проверки брандмауэра: {}", "Firewall check failed: {}"), e.getMessage());
            return false;
        }
    }

    String createScript() {
        return lookup()+"""
                if ($valid.Count -eq 0) {
                    $rule=New-Object -ComObject HNetCfg.FWRule
                    $rule.Name=$name
                    $rule.Protocol=6
                    $rule.LocalPorts='%d'
                    $rule.RemoteAddresses='LocalSubnet'
                    $rule.Direction=1
                    $rule.Action=1
                    $rule.Enabled=$true
                    $policy.Rules.Add($rule)
                }
                """.formatted(port);
    }

    public void createAsAdministrator() throws IOException {
        var batch = new SetupBatch(null, SetupBatch::elevate);
        batch.firewall(this);
        String error = batch.run().getFirst();
        if (error!=null) throw new IOException(error);
    }

    public void deleteAsAdministrator() throws IOException {
        LOG.info(tr("Удаление правила брандмауэра '{}'", "Deleting firewall rule '{}'"), ruleName());
        int exitCode = WindowsCommandRunner.runAsAdministratorWithUacPromptAndWait("netsh.exe", List.of(
                "advfirewall", "firewall", "delete", "rule", "name=\"" + ruleName() + "\""));
        if (exitCode != 0)
            throw new IOException(tr("Не удалось удалить правило брандмауэра (код ", "Could not delete firewall rule (code ") + exitCode + ").");
    }
}
