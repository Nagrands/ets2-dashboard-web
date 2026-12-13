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
    public String theme = "dark";
    public String ets2GamePath;
    public String atsGamePath;
    public String defaultNetworkInterface;
    public boolean firewallSetupHadErrors;
    public boolean checkUpdatesOnStartup;

    public Set<String> favorites = new LinkedHashSet<>();
    public volatile int telemetryHz = 30;
    private transient SettingsStore store;

    public static PersistedSettings load(Path file) {
        var store = new SettingsStore(file);
        var settings = store.read();
        settings.store = store;
        if (settings.favorites == null) settings.favorites = new LinkedHashSet<>();
        if (settings.telemetryHz != 20 && settings.telemetryHz != 60) settings.telemetryHz = 30;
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
