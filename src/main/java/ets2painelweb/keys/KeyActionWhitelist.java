package ets2painelweb.keys;

import static ets2painelweb.Language.tr;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public final class KeyActionWhitelist {

    public record Action(String name, int scancode, String key, String description) {}

    private static final ObjectMapper JSON = new ObjectMapper()
            .enable(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    private final ObjectNode document;
    private final Map<String, Action> actionsByName;

    private KeyActionWhitelist(ObjectNode document, Map<String, Action> actionsByName) {
        this.document = document;
        this.actionsByName = Collections.unmodifiableMap(actionsByName);
    }

    public static KeyActionWhitelist defaults() {
        Map<String, Action> actions = new LinkedHashMap<>();
        add(actions, "parkbrake", 0x39, "Space", tr("Ручник", "Parking brake"));
        add(actions, "wiperup", 0x19, "P", tr("Ускорить дворники", "Wipers up"));
        add(actions, "wiperdown", 0x2E, "C", tr("Замедлить дворники", "Wipers down"));
        add(actions, "trailer", 0x14, "T", tr("Прицеп", "Trailer coupling"));
        add(actions, "hazard", 0x21, "F", tr("Аварийка", "Hazards"));
        add(actions, "startstop", 0x10, "Q", tr("Зажигание", "Ignition"));
        add(actions, "engine", 0x12, "E", tr("Двигатель", "Engine"));
        add(actions, "ok", 0x1C, "Enter", tr("Подтвердить", "Confirm"));
        ObjectNode document = JSON.createObjectNode();
        ObjectNode entries = document.putObject("acoes");
        actions.forEach((name, action) -> entries.putObject(name)
                .put("scancode", "0x%02X".formatted(action.scancode()))
                .put("tecla", action.key()).put("descricao", action.description()));
        return new KeyActionWhitelist(document, actions);
    }

    public static KeyActionWhitelist load(Path keysJson) throws IOException {
        return Files.notExists(keysJson) ? defaults() : read(keysJson);
    }

    public static KeyActionWhitelist read(Path path) throws IOException {
        return parse(JSON.readTree(path.toFile()));
    }

    private static KeyActionWhitelist parse(JsonNode document) throws IOException {
        JsonNode actionsNode = document.path("acoes");
        if (!actionsNode.isObject()) throw new IOException(tr("Нет объекта acoes", "Missing acoes object"));
        Map<String, Action> actions = new LinkedHashMap<>();
        var entries = actionsNode.fields();
        while (entries.hasNext()) {
            var entry = entries.next();
            String name = entry.getKey().toLowerCase(Locale.ROOT);
            if (name.isBlank() || actions.containsKey(name))
                throw new IOException(tr("Пустое или повторное действие", "Empty or duplicate action"));
            int scancode = parseScancode(entry.getValue().path("scancode").asText());
            add(actions, name, scancode, entry.getValue().path("tecla").asText(""),
                    entry.getValue().path("descricao").asText(""));
        }
        if (actions.isEmpty()) throw new IOException(tr("В keys.json нет действий", "No actions in keys.json"));
        return new KeyActionWhitelist((ObjectNode) document, actions);
    }

    public KeyActionWhitelist withKey(String name, int scancode, String key) throws IOException {
        ObjectNode updated = document.deepCopy();
        var fields = updated.path("acoes").fields();
        while (fields.hasNext()) {
            var entry = fields.next();
            if (entry.getKey().toLowerCase(Locale.ROOT).equals(name)) {
                ((ObjectNode) entry.getValue()).put("scancode", "0x%02X".formatted(scancode)).put("tecla", key);
                return parse(updated);
            }
        }
        throw new IllegalArgumentException(name);
    }

    public void write(Path file) throws IOException {
        Path directory = file.toAbsolutePath().getParent();
        Files.createDirectories(directory);
        Path temporary = Files.createTempFile(directory, "keys-", ".tmp");
        try {
            JSON.writerWithDefaultPrettyPrinter().writeValue(temporary.toFile(), document);
            try {
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    static int parseScancode(String text) throws IOException {
        String normalized = text.trim().toLowerCase(Locale.ROOT);
        try {
            int value = normalized.startsWith("0x")
                    ? Integer.parseInt(normalized.substring(2), 16)
                    : Integer.parseInt(normalized);
            if (value <= 0 || value > 0xFFFF) throw new NumberFormatException();
            return value;
        } catch (NumberFormatException e) {
            throw new IOException(tr("Недопустимый скан-код в keys.json: ", "Invalid scancode in keys.json: ") + text);
        }
    }

    private static void add(Map<String, Action> actions, String name, int scancode, String key, String description) {
        actions.put(name, new Action(name, scancode, key, description));
    }

    public Optional<Action> find(String name) {
        if (name == null) return Optional.empty();
        return Optional.ofNullable(actionsByName.get(name.toLowerCase(Locale.ROOT)));
    }

    public Map<String, Action> all() {
        return actionsByName;
    }
}
