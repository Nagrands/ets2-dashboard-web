package ets2painelweb.keys;

import static ets2painelweb.Language.tr;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public final class KeyActionWhitelist {

    public record Action(String name, int scancode, String key, String description) {}

    private final Map<String, Action> actionsByName;

    private KeyActionWhitelist(Map<String, Action> actionsByName) {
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
        return new KeyActionWhitelist(actions);
    }

    public static KeyActionWhitelist load(Path keysJson) throws IOException {
        if (!Files.exists(keysJson)) return defaults();
        JsonNode actionsNode = new ObjectMapper().readTree(keysJson.toFile()).path("acoes");
        Map<String, Action> actions = new LinkedHashMap<>();
        var entries = actionsNode.fields();
        while (entries.hasNext()) {
            var entry = entries.next();
            String name = entry.getKey().toLowerCase(Locale.ROOT);
            int scancode = parseScancode(entry.getValue().path("scancode").asText());
            add(actions, name, scancode, entry.getValue().path("tecla").asText(""),
                    entry.getValue().path("descricao").asText(""));
        }
        if (actions.isEmpty()) throw new IOException(tr("В keys.json нет действий", "No actions in keys.json"));
        return new KeyActionWhitelist(actions);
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
