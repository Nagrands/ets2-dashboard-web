package ets2painelweb.config;

import ets2painelweb.catalog.PanelCatalog;

import java.io.IOException;
import java.nio.file.*;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.Set;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.slf4j.LoggerFactory;
import static ets2painelweb.Language.tr;

final class SettingsStore {
    static final ObjectMapper JSON = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
    private final Path file;
    private final ObjectNode extra = JSON.createObjectNode();
    private boolean preserveOriginal;

    SettingsStore(Path file) {
        this.file = file.toAbsolutePath();
    }

    PersistedSettings read() {
        if (Files.notExists(file)) {
            var fresh = new PersistedSettings();
            fresh.checkUpdatesOnStartup = true;
            return fresh;
        }
        try (var stream = Files.newInputStream(file)) {
            JsonNode root = JSON.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readTree(stream);
            if (!(root instanceof ObjectNode input)) throw new IOException("Expected a JSON object");
            var valid = JSON.createObjectNode();
            var defaults = JSON.valueToTree(new PersistedSettings());
            input.fields().forEachRemaining(field -> {
                String key = field.getKey();
                JsonNode value = field.getValue();
                if (!defaults.has(key)) {
                    extra.set(key, value);
                } else if ((key.equals("favorites") || key.equals("collapsedGroups")) && value.isArray()) {
                    var items = valid.putArray(key);
                    for (var item : value) {
                        if (item.isTextual() && !item.asText().isBlank()) items.add(key.equals("favorites") ? PanelCatalog.canonicalId(item.asText()) : item.asText());
                        else preserveOriginal = true;
                    }
                } else if (validField(key, value)) {
                    valid.set(key, value);
                } else {
                    preserveOriginal = true;
                }
            });
            if (preserveOriginal) LoggerFactory.getLogger(SettingsStore.class).warn(
                    tr("Пропущены неверные поля settings.json", "Skipped invalid settings.json fields"));
            if ("system".equals(valid.path("theme").asText())) valid.put("theme", "dark");
            return JSON.treeToValue(valid, PersistedSettings.class);
        } catch (IOException e) {
            preserveOriginal = true;
            LoggerFactory.getLogger(SettingsStore.class).warn(tr("Ошибка settings.json: {}", "Invalid settings.json: {}"), e.getMessage());
            return new PersistedSettings();
        }
    }

    private static boolean validField(String key, JsonNode value) {
        return switch (key) {
            case "language" -> Set.of("ru", "en").contains(value.asText());
            case "bindIp" -> value.isTextual();
            case "tcpPort" -> value.isNull() || (value.isIntegralNumber() && value.canConvertToInt()
                    && value.intValue() >= 1 && value.intValue() <= 65535);
            case "theme" -> Set.of("dark", "light", "system").contains(value.asText());
            case "telemetryHz" -> value.isIntegralNumber() && value.canConvertToInt()
                    && Set.of(20, 30, 60).contains(value.intValue());
            case "sidebarCollapsed", "firewallSetupHadErrors", "checkUpdatesOnStartup" -> value.isBoolean();
            case "lastNotifiedVersion", "routeMapPath", "ets2GamePath", "atsGamePath", "defaultNetworkInterface" -> value.isNull() || value.isTextual();
            default -> false;
        };
    }

    private void backupOriginal() throws IOException {
        Path backup = Files.createTempFile(file.getParent(), "settings.json.", ".bak");
        try {
            Files.copy(file, backup, StandardCopyOption.REPLACE_EXISTING);
            preserveOriginal = false;
        } catch (IOException e) {
            Files.deleteIfExists(backup);
            throw e;
        }
    }

    void write(PersistedSettings draft) throws IOException {
        Files.createDirectories(file.getParent());
        Path temp = Files.createTempFile(file.getParent(), ".settings-", ".tmp");
        try {
            ObjectNode data = JSON.valueToTree(draft);
            data.setAll(extra);
            JSON.writeValue(temp.toFile(), data);
            if (preserveOriginal) backupOriginal();
            Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
