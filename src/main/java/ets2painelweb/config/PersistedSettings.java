package ets2painelweb.config;

import static ets2painelweb.Language.tr;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@JsonIgnoreProperties(ignoreUnknown = true)
public final class PersistedSettings {

    private static final Logger LOG = LoggerFactory.getLogger(PersistedSettings.class);
    private static final ObjectMapper JSON = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);

    public String language = "ru";
    public String theme = "dark";
    public String ets2GamePath;
    public String atsGamePath;
    public String defaultNetworkInterface;
    public boolean firewallSetupHadErrors;
    public boolean checkUpdatesOnStartup;

    private transient Path file;

    public static PersistedSettings load(Path file) {
        PersistedSettings settings = null;
        if (Files.exists(file)) {
            try {
                settings = JSON.readValue(file.toFile(), PersistedSettings.class);
            } catch (IOException e) {
                LOG.warn(tr("Ошибка settings.json, использованы стандартные настройки: {}", "Invalid settings.json, using defaults: {}"), e.getMessage());
            }
        }
        if (settings == null) settings = new PersistedSettings();
        settings.file = file;
        return settings;
    }

    public void save() {
        trySave();
    }

    public synchronized boolean trySave() {
        if (file == null) return false;
        try {
            Files.createDirectories(file.getParent());
            JSON.writeValue(file.toFile(), this);
            return true;
        } catch (IOException e) {
            LOG.error(tr("Не удалось записать {}", "Could not write {}"), file, e);
            return false;
        }
    }
}
