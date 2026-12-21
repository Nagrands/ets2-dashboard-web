package ets2painelweb.web;

import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.ObjectMapper;
import ets2painelweb.setup.SteamLibraryLocator;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.*;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import org.slf4j.LoggerFactory;

/** One offline preparation per application launch. Keep a single graph for all connected clients. */
final class RouteMaps implements AutoCloseable {
    private static final String FILE = "network.local.json";
    private static final ObjectMapper JSON = new ObjectMapper();
    private final Path directory, legacy, probe;
    private final Generator generator;
    private Thread worker;
    private Path served;
    private volatile boolean verified, legacyReady;
    private volatile List<String> failedDlc = List.of();
    private volatile int status = 404;

    interface Generator {
        void run(Path probe, Path game, Path work) throws Exception;
    }

    RouteMaps(Path root) { this(root, RouteMaps::generate); }

    RouteMaps(Path root, Generator generator) {
        directory = root.resolve("maps/ets2");
        legacy = root.resolve(FILE);
        probe = root.resolve("route-probe");
        this.generator = generator;
    }

    synchronized void start(String configured) {
        if (worker != null) return;
        status = 202;
        worker = Thread.ofPlatform().daemon().name("ets2-map").start(() -> {
            try {
                Path cache = directory.resolve(FILE), stamp = directory.resolve("version.txt");
                String cachedKey = null;
                if (Files.isRegularFile(cache, LinkOption.NOFOLLOW_LINKS) && Files.isRegularFile(stamp)) {
                    String saved = Files.readString(stamp);
                    String suffix = " " + digest(cache);
                    if (saved.endsWith(suffix)) {
                        cachedKey = saved.substring(0,saved.length()-suffix.length());
                        verified = true;
                    }
                }
                legacyReady = !verified && validLegacy();
                Path game = locate(configured);
                if (game == null) { status = 404; return; }
                prepare(game, cachedKey);
                status = 200;
            } catch (InterruptedException stopped) {
                Thread.currentThread().interrupt();
            } catch (Exception failure) {
                status = 503;
                LoggerFactory.getLogger(RouteMaps.class).warn("RouteProbe", failure);
            }
        });
    }

    private static Path locate(String configured) {
        if (configured != null && !configured.isBlank()) {
            try {
                Path path = Path.of(configured).toAbsolutePath();
                if (Files.isRegularFile(path.resolve("base_map.scs"))) return path;
            } catch (InvalidPathException ignored) { }
        }
        return SteamLibraryLocator.findGameFolder("Euro Truck Simulator 2").orElse(null);
    }

    List<String> failedDlc() { return failedDlc; }

    int status() { return status; }

    synchronized Path current() {
        if (served != null) return served;
        Path cache = directory.resolve(FILE);
        if (verified && Files.isRegularFile(cache, LinkOption.NOFOLLOW_LINKS)) served = cache;
        else if ((worker == null || legacyReady) && Files.isRegularFile(legacy, LinkOption.NOFOLLOW_LINKS)) served = legacy;
        return served;
    }

    private static String digest(Path path) throws Exception {
        var hash = MessageDigest.getInstance("SHA-256");
        try (var in = Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS)) {
            in.transferTo(new DigestOutputStream(OutputStream.nullOutputStream(), hash));
        }
        return HexFormat.of().formatHex(hash.digest());
    }

    private String fingerprint(Path game) throws Exception {
        var key = new StringBuilder(digest(probe.resolve("probe.cjs")));
        for (String file : new String[]{"base_map.scs","base.scs","base_share.scs","def.scs"}) {
            Path archive = game.resolve(file);
            key.append('|').append(Files.size(archive)).append('@').append(Files.getLastModifiedTime(archive));
        }
        try (var files = Files.list(game)) {
            for (Path archive : files.filter(f -> f.getFileName().toString().matches("(?i)dlc_[a-z0-9_]+[.]scs"))
                    .sorted().toList()) {
                key.append('|').append(archive.getFileName()).append(':');
                try {
                    key.append(Files.size(archive)).append('@').append(Files.getLastModifiedTime(archive));
                } catch (IOException unavailable) {
                    key.append("unavailable");
                }
            }
        }
        return key.toString();
    }

    private void prepare(Path game, String cachedKey) throws Exception {
        String key = fingerprint(game);
        Path cache = directory.resolve(FILE);
        if (key.equals(cachedKey)) return;
        Files.createDirectories(directory);
        Path pending = directory.resolve("pending.json");
        Path pendingStamp = directory.resolve("pending.txt");
        if (Files.isRegularFile(pending, LinkOption.NOFOLLOW_LINKS) && Files.isRegularFile(pendingStamp)
                && Files.readString(pendingStamp).equals(key + " " + digest(pending))) {
            synchronized (this) {
                if (!cache.equals(served)) publish(pending, pendingStamp);
            }
            return;
        }
        Path work = Files.createTempDirectory(directory, "build-");
        try {
            generator.run(probe, game, work);
            Path candidate = work.resolve(FILE);
            var report = JSON.readTree(work.resolve("report.json").toFile());
            var failures = new ArrayList<String>();
            report.path("dlc").path("failed").fieldNames().forEachRemaining(name -> {
                if (name.matches("(?i)dlc_[a-z0-9_]+[.]scs")) failures.add(name);
            });
            failedDlc = List.copyOf(failures);
            if (!"DECODED".equals(report.path("status").asText())
                    || report.path("assets").path("archives").asInt() != 4
                    || !"complete".equals(report.path("stage").asText())
                    || !"SAMPLE_FOUND".equals(report.path("routing").path("status").asText())
                    || report.path("cacheBytes").asLong() != Files.size(candidate))
                throw new IOException("Incomplete RouteProbe result");
            validate(candidate);
            // Partial maps are usable on a fresh install but never count as up to date.
            if (!failures.isEmpty() && (verified || legacyReady)) return;
            String candidateKey = failures.isEmpty() ? key : "partial";
            Path version = Files.writeString(work.resolve("version.txt"), candidateKey + " " + digest(candidate));
            if (!key.equals(fingerprint(game))) throw new IOException("Game changed during extraction");
            synchronized (this) {
                if (Thread.currentThread().isInterrupted()) return;
                // Defer replacing a graph already in use until the next launch.
                if (cache.equals(served)) {
                    replace(candidate, pending);
                    replace(version, pendingStamp);
                } else publish(candidate, version);
            }
        } finally {
            Path report = work.resolve("report.json");
            if (Files.isRegularFile(report, LinkOption.NOFOLLOW_LINKS)) replace(report, directory.resolve("report.json"));
            for (String name : new String[]{FILE,"version.txt","overview.local.svg"})
                Files.deleteIfExists(work.resolve(name));
            Files.deleteIfExists(work);
        }
    }

    private boolean validLegacy() {
        if (!Files.isRegularFile(legacy, LinkOption.NOFOLLOW_LINKS)) return false;
        try {
            validate(legacy);
            return true;
        } catch (IOException invalid) { return false; }
    }

    private static void replace(Path from, Path to) throws IOException {
        Files.move(from, to, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    }

    private void publish(Path candidate, Path stamp) throws IOException {
        replace(candidate, directory.resolve(FILE));
        verified = true;
        replace(stamp, directory.resolve("version.txt"));
    }

    static void validate(Path file) throws IOException {
        var required = new HashSet<>(Set.of("nodes","edges","depots","sample"));
        boolean format = false;
        try (var parser = JSON.createParser(file.toFile())) {
            if (parser.nextToken() != JsonToken.START_OBJECT) throw new IOException("Expected network");
            while (parser.nextToken() == JsonToken.FIELD_NAME) {
                String name = parser.currentName();
                var token = parser.nextToken();
                if (name.equals("format")) format = token == JsonToken.VALUE_NUMBER_INT && parser.getIntValue() == 3;
                if (required.remove(name)) {
                    if (token != JsonToken.START_ARRAY || parser.nextToken() == JsonToken.END_ARRAY)
                        throw new IOException("Empty " + name);
                    do { parser.skipChildren(); } while (parser.nextToken() != JsonToken.END_ARRAY);
                } else parser.skipChildren();
            }
            if (!format || !required.isEmpty() || parser.nextToken() != null) throw new IOException("Invalid network");
        }
    }

    private static void generate(Path probe, Path game, Path work) throws Exception {
        var builder = new ProcessBuilder(probe.resolve("node.exe").toString(), probe.resolve("probe.cjs").toString(),
                game.toString(), "--en", "--embedded").directory(work.toFile())
                .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD);
        builder.environment().remove("NODE_OPTIONS");
        var process = builder.start();
        try {
            if (!process.waitFor(15, TimeUnit.MINUTES) || process.exitValue() != 0)
                throw new IOException("RouteProbe failed or timed out");
        } finally {
            if (process.isAlive()) process.destroyForcibly().waitFor();
        }
    }

    @Override public synchronized void close() {
        if (worker != null) worker.interrupt();
    }
}
