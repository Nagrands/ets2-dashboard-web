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
import java.util.List;
import java.util.ArrayList;
import java.util.Optional;

public final class KeyActionWhitelist {

    public enum Mode { PRESS, HOLD, TIMER, TOGGLE }
    public static final List<String> ICONS = List.of("●","Ⓟ","⚠","↟","↡","⇄","✓","⚙","☀","☂","♪","⚡","◉","↗","↙","⊕","⊖","❄","◀","▶");
    public record Action(String name, int scancode, String key, String description,
                         Mode mode, int duration, int modifiers, boolean visible, String icon, String title) {
        public Action(String name, int scan, String key, String description) {
            this(name, scan, key, description, Mode.PRESS, 1000, 0, true, "", "");
        }
        public List<Integer> codes() {
            List<Integer> keys = new ArrayList<>();
            if ((modifiers & 1) != 0) keys.add(29);
            if ((modifiers & 2) != 0) keys.add(42);
            if ((modifiers & 4) != 0) keys.add(56);
            if (!keys.contains(scancode)) keys.add(scancode);
            return keys;
        }
        public String binding() {
            return ((modifiers & 1) != 0 ? "Ctrl+" : "") + ((modifiers & 2) != 0 ? "Shift+" : "")
                    + ((modifiers & 4) != 0 ? "Alt+" : "") + key;
        }
    }

    public KeyActionWhitelist ordered(List<Action> list) {
        ObjectNode copy = document.deepCopy();
        ObjectNode entries = copy.putObject("acoes");
        copy.put("formatVersion", 2);
        Map<String,Action> actions = new LinkedHashMap<>();
        Map<String,ObjectNode> previous = new LinkedHashMap<>();
        document.path("acoes").fields().forEachRemaining(e ->
                previous.put(e.getKey().toLowerCase(Locale.ROOT),(ObjectNode)e.getValue()));
        for (Action a : list) {
            ObjectNode node = JSON.createObjectNode();
            if (previous.containsKey(a.name())) node.setAll(previous.get(a.name()));
            node.put("scancode","0x%02X".formatted(a.scancode())).put("tecla",a.key()).put("descricao",a.description())
                .put("mode",a.mode().name()).put("duration",a.duration()).put("modifiers",a.modifiers())
                .put("visible",a.visible()).put("icon",a.icon()).put("title",a.title());
            entries.set(a.name(), node);
            actions.put(a.name(),a);
        }
        return new KeyActionWhitelist(copy,actions);
    }

    public KeyActionWhitelist merge(KeyActionWhitelist other, boolean overwrite) {
        var merged = new LinkedHashMap<>(all());
        other.all().forEach((id,a) -> {
            if (overwrite || !merged.containsKey(id)) merged.put(id,a);
        });
        var result = ordered(new ArrayList<>(merged.values()));
        other.document.path("acoes").fields().forEachRemaining(e -> {
            String id = e.getKey().toLowerCase(Locale.ROOT);
            if (overwrite || !all().containsKey(id))
                ((ObjectNode)result.document.path("acoes").path(id)).setAll(((ObjectNode)e.getValue()).deepCopy());
        });
        return result;
    }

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
        add(actions, "turnleft", 0x1A, "[", tr("Левый поворотник", "Left indicator"));
        add(actions, "turnright", 0x1B, "]", tr("Правый поворотник", "Right indicator"));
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
            var node = entry.getValue();
            int ms = node.path("duration").asInt(1000);
            int mods = node.path("modifiers").asInt();
            String icon = node.path("icon").asText("");
            try {
                if (ms < 1 || ms > 3600000 || mods < 0 || mods > 7 || (!icon.isEmpty() && !ICONS.contains(icon)))
                    throw new IllegalArgumentException();
                actions.put(name,new Action(name,scancode,node.path("tecla").asText(""),node.path("descricao").asText(""),
                    Mode.valueOf(node.path("mode").asText("PRESS")),ms,mods,node.path("visible").asBoolean(true),
                    icon,node.path("title").asText("")));
            } catch (IllegalArgumentException ex) {
                throw new IOException(tr("Ошибка команды ", "Invalid command ") + name,ex);
            }
        }
        if (actions.isEmpty() && document.path("formatVersion").asInt() != 2) throw new IOException(tr("В keys.json нет действий", "No actions in keys.json"));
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
