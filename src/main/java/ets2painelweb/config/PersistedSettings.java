package ets2painelweb.config;

import static ets2painelweb.Language.tr;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import static ets2painelweb.config.SettingsStore.JSON;
import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Consumer;
import org.slf4j.LoggerFactory;

@JsonIgnoreProperties(ignoreUnknown = true)
public final class PersistedSettings {
    public String language = "ru";
    public boolean sidebarCollapsed;
    public String theme = "dark";
    public String ets2GamePath;
    public String routeMapPath;
    public String atsGamePath;
    public String defaultNetworkInterface;
    public String bindIp = "";
    public Integer tcpPort;
    public boolean firewallSetupHadErrors;
    public boolean checkUpdatesOnStartup;
    public String lastNotifiedVersion;

    public Set<String> favorites = new LinkedHashSet<>();
    public Set<String> collapsedGroups = new LinkedHashSet<>();
    public volatile int telemetryHz = 30;
    private transient SettingsStore store;

    public static PersistedSettings load(Path file) {
        var store = new SettingsStore(file);
        var settings = store.read();
        settings.store = store;
        return settings;
    }

    // Callers keep the same settings instance. Only publish a successfully written draft.
    public synchronized boolean update(Consumer<PersistedSettings> change) {
        if (store == null) return false;
        var draft = JSON.convertValue(this, PersistedSettings.class);
        change.accept(draft);
        try {
            store.write(draft);
            JSON.updateValue(this, draft);
            return true;
        } catch (IOException e) {
            LoggerFactory.getLogger(PersistedSettings.class).error(tr("Ошибка записи настроек", "Settings write failed"), e);
            return false;
        }
    }
}
