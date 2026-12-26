package ets2painelweb.catalog;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;
import static ets2painelweb.Language.tr;

/** Checks local dependencies without executing panel scripts or fetching URLs. */
public record PanelHealth(int ready, int total, List<Problem> problems) {
    private static final Pattern FILE = Pattern.compile(
            "(?:[\"']|url\\(\\s*)([./\\w-]+\\.(?:js|css|html|svg|png|jpe?g|gif|webp))(?=[?#\"')])",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern BASE = Pattern.compile("useBaseSkinWithOverrides\\(['\"]([\\w-]+)['\"]");

    public record Problem(String panel, String file, boolean invalid) {
        public String message() {
            return panel + " · " + file + " · " + (invalid
                    ? tr("Некорректная конфигурация", "Invalid configuration")
                    : tr("Отсутствует или недоступен", "Missing or inaccessible"));
        }
    }

    public static PanelHealth failed() {
        return new PanelHealth(0, 0, List.of(new Problem("HTML", "skins", false)));
    }

    public static PanelHealth scan(Path html) {
        List<Problem> problems = new ArrayList<>();
        int total = 0, ready = 0;
        try {
            Path root = html.toRealPath();
            var definitions = new HashMap<String, PanelDefinition>();
            for (var panel : PanelCatalog.read(root)) definitions.put(panel.id(), panel);
            var dependencies = new HashMap<Path, List<Path>>();
            try (var dirs = Files.list(root.resolve("skins"))) {
                for (Path dir : dirs.filter(Files::isDirectory).sorted().toList()) {
                    String id = dir.getFileName().toString();
                    // modern is the shared renderer for legacy aliases, not a catalog entry.
                    if (id.equals("modern") || !PanelCatalog.canonicalId(id).equals(id)) continue;
                    total++;
                    var definition = definitions.get(id);
                    if (definition == null) {
                        problems.add(new Problem(id, "config.json", Files.isReadable(dir.resolve("config.json"))));
                        continue;
                    }
                    int before = problems.size();
                    var pending = new ArrayDeque<Path>();
                    pending.add(root.resolve("dashboard-host.html"));
                    Path renderer = definition.config().path("type").asText().equals("modern")
                            ? root.resolve("skins/modern") : dir;
                    for (String file : List.of("dashboard.js", "dashboard.html", "dashboard.css"))
                        pending.add(renderer.resolve(file));
                    pending.add(dir.resolve("dashboard.jpg"));
                    pending.add(dir.resolve("dashboard.en.jpg"));
                    var seen = new HashSet<Path>();
                    while (!pending.isEmpty()) {
                        Path file = pending.remove().normalize();
                        if (!seen.add(file)) continue;
                        try {
                            var links = dependencies.get(file);
                            if (links == null) {
                                links = references(root, file);
                                dependencies.put(file, links);
                            }
                            pending.addAll(links);
                        } catch (IOException e) {
                            problems.add(new Problem(id, root.relativize(file).toString(), false));
                        }
                    }
                    if (before == problems.size()) ready++;
                }
            }
        } catch (IOException | DirectoryIteratorException | java.io.UncheckedIOException e) {
            return failed();
        }
        return total == 0 ? failed() : new PanelHealth(ready, total, List.copyOf(problems));
    }

    private static List<Path> references(Path root, Path file) throws IOException {
        if (!file.startsWith(root) || !file.toRealPath().startsWith(root)
                || !Files.isRegularFile(file) || !Files.isReadable(file)) throw new IOException();
        if (!file.toString().matches("(?i).*\\.(js|css|html|svg)$")) return List.of();
        String text = Files.readString(file);
        var links = new ArrayList<Path>();
        var refs = FILE.matcher(text);
        while (refs.find()) {
            String path = refs.group(1);
            // Shared scripts construct these URLs using the selected skin.
            if (file.startsWith(root.resolve("scripts")) && Set.of("dashboard.js", "dashboard.html",
                    "dashboard.css", ".en.jpg", "/dashboard.jpg", "/dashboard.en.jpg").contains(path)) continue;
            if (path.startsWith("//")) continue;
            links.add(path.startsWith("/") ? root.resolve(path.substring(1)) : file.resolveSibling(path));
        }
        var base = BASE.matcher(text);
        while (base.find()) links.add(root.resolve("skins").resolve(base.group(1)).resolve("dashboard.js"));
        return links;
    }
}
