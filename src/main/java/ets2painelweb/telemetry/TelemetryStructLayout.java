package ets2painelweb.telemetry;

import static ets2painelweb.Language.tr;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class TelemetryStructLayout {

    public static final String GENERATED_LAYOUT_RESOURCE = "/telemetry-layout.json";

    public enum Type {
        U8(1), I32(4), U32(4), I64(8), U64(8), F32(4), F64(8);
        public final int size;
        Type(int size) { this.size = size; }
    }

    public record Field(String name, int offset, Type type, int count) {
        public int byteSize() { return type.size * count; }
    }

    private static volatile TelemetryStructLayout instance;

    private final int totalBytes;
    private final Map<String, Field> fields;

    private TelemetryStructLayout(int totalBytes, Map<String, Field> fields) {
        this.totalBytes = totalBytes;
        this.fields = Collections.unmodifiableMap(fields);
    }

    public static TelemetryStructLayout get() {
        TelemetryStructLayout layout = instance;
        if (layout == null) {
            synchronized (TelemetryStructLayout.class) {
                layout = instance;
                if (layout == null) instance = layout = loadResource(GENERATED_LAYOUT_RESOURCE);
            }
        }
        return layout;
    }

    static TelemetryStructLayout loadResource(String resource) {
        try (InputStream in = TelemetryStructLayout.class.getResourceAsStream(resource)) {
            if (in == null) throw new IllegalStateException(tr("Не найден ресурс: ", "Resource not found: ") + resource);
            JsonNode root = new ObjectMapper().readTree(in);
            Map<String, Field> fieldsByName = new LinkedHashMap<>();
            for (JsonNode node : root.get("fields")) {
                Field field = new Field(
                        node.get("name").asText(),
                        node.get("offset").asInt(),
                        Type.valueOf(node.get("type").asText().toUpperCase()),
                        node.get("count").asInt());
                fieldsByName.put(field.name(), field);
            }
            return new TelemetryStructLayout(root.get("size").asInt(), fieldsByName);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public int totalBytes() { return totalBytes; }

    public Map<String, Field> fields() { return fields; }

    public Field field(String name) {
        Field field = fields.get(name);
        if (field == null) throw new IllegalArgumentException(tr("Неизвестное поле телеметрии: ", "Unknown telemetry field: ") + name);
        return field;
    }
}
