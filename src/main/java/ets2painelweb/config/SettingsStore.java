package ets2painelweb.config;

import java.io.IOException;
import java.nio.file.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.slf4j.LoggerFactory;
import static ets2painelweb.Language.tr;

final class SettingsStore {
    static final ObjectMapper JSON = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
    private final Path file;

    SettingsStore(Path file) {
        this.file = file.toAbsolutePath();
    }

    PersistedSettings read() {
        if (Files.exists(file)) {
            try {
                var settings = JSON.readValue(file.toFile(), PersistedSettings.class);
                if (settings != null) return settings;
            } catch (IOException e) {
                LoggerFactory.getLogger(SettingsStore.class).warn(tr("Ошибка settings.json: {}", "Invalid settings.json: {}"), e.getMessage());
            }
        }
        return new PersistedSettings();
    }

    void write(PersistedSettings draft) throws IOException {
        Files.createDirectories(file.getParent());
        Path temp = Files.createTempFile(file.getParent(), ".settings-", ".tmp");
        try {
            JSON.writeValue(temp.toFile(), draft);
            Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
