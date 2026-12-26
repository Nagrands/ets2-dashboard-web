package ets2painelweb.catalog;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import org.slf4j.LoggerFactory;
import static ets2painelweb.Language.tr;

public final class PanelCatalog {
    private static final ObjectMapper JSON = new ObjectMapper();
    public static String canonicalId(String id) {
        return switch (id) {
            case "digital", "gauges", "controls" -> "premium-digital";
            default -> id;
        };
    }

    private PanelCatalog() {}

    public static List<PanelDefinition> read(Path html) {
        var panels = new ArrayList<PanelDefinition>();
        Path skins = html.resolve("skins");
        if (!Files.isDirectory(skins)) return List.of();
        try (var dirs = Files.newDirectoryStream(skins)) {
            for (Path dir : dirs) {
                Path file = dir.resolve("config.json");
                if (!Files.isRegularFile(file)) continue;
                try {
                    var node = JSON.readTree(file.toFile()).path("config");
                    if (!(node instanceof ObjectNode config) || !node.path("name").isTextual()
                            || !dir.getFileName().toString().equals(node.path("name").asText()))
                        throw new IOException(tr("Имя панели не совпадает с папкой", "Dashboard ID must match its folder"));
                    if (!canonicalId(config.path("name").asText()).equals(config.path("name").asText())) continue;
                    panels.add(new PanelDefinition(config));
                } catch (IOException e) {
                    LoggerFactory.getLogger(PanelCatalog.class).warn("{}: {}", file, e.getMessage());
                }
            }
        } catch (IOException | DirectoryIteratorException e) {
            LoggerFactory.getLogger(PanelCatalog.class).warn("{}: {}", skins, e.getMessage());
        }
        panels.sort(Comparator.comparingInt(PanelDefinition::order).thenComparing(PanelDefinition::id));
        return List.copyOf(panels);
    }
}
