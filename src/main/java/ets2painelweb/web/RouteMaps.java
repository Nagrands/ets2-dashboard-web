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

/** A single worker checks local archives, builds offline and publishes between trips. */
public final class RouteMaps implements AutoCloseable, MapControl {
    private static final String FILE = "network.local.json";
    private static final ObjectMapper JSON = new ObjectMapper();
    private final Path directory, legacy, probe;
    private final Generator generator;
    private final long pollMillis, quietMillis, retryMillis;
    private Thread worker;
    private volatile Progress progress = new Progress("checking",0,0);
    private volatile Path source;
    private volatile List<String> loaded = List.of();
    private volatile String reason = "";
    private volatile String configured, manual;
    private volatile boolean queued;
    private boolean forced;

    @Override public Snapshot snapshot() {
        return new Snapshot(state(),progress,source,directory,loaded,failedDlc,reason,queued);
    }

    Progress progress() { return progress; }

    @Override public synchronized void rebuild(String gameFolder, String manual) {
        this.manual = manual;
        configured = gameFolder;
        queued = true;
    }

    private synchronized void acceptRequest() {
        if (!queued) return;
        forced = true;
        cachedKey = null;
        queued = false;
        waiting = false;
    }

    private void stage(String name) { progress = new Progress(name,0,0); }

    private boolean active;
    private volatile boolean waiting;
    private volatile String version = java.util.UUID.randomUUID().toString();
    private String cachedKey;
    private Path served;
    private volatile boolean verified, legacyReady;
    private volatile List<String> failedDlc = List.of();
    private volatile int status = 404;

    interface Generator {
        void run(Path probe, Path game, Path work) throws Exception;
    }

    public RouteMaps(Path root) { this(root, null, 5000, 30000, 120000); }

    RouteMaps(Path root, Generator generator) {
        this(root,generator,0,0,0);
    }

    RouteMaps(Path root, Generator generator, long pollMillis, long quietMillis, long retryMillis) {
        this.pollMillis = pollMillis;
        this.quietMillis = quietMillis;
        this.retryMillis = retryMillis;
        directory = root.resolve("maps/ets2");
        legacy = root.resolve(FILE);
        probe = root.resolve("route-probe");
        this.generator = generator == null ? this::generate : generator;
    }

    void start(String configured) { start(configured,null); }

    public synchronized void start(String configured, String manual) {
        if (worker != null) return;
        status = 202;
        this.configured = configured;
        this.manual = manual;
        worker = Thread.ofPlatform().daemon().name("ets2-map").start(() -> {
            try {
                watch();
            } catch (InterruptedException stopped) {
                Thread.currentThread().interrupt();
            }
        });
    }

    private void readCache() throws Exception {
        Path cache = directory.resolve(FILE), stamp = directory.resolve("version.txt");
        if (Files.isRegularFile(cache, LinkOption.NOFOLLOW_LINKS) && Files.isRegularFile(stamp)) {
            String saved = Files.readString(stamp);
            String suffix = " " + digest(cache);
            if (saved.endsWith(suffix)) {
                cachedKey = saved.substring(0,saved.length()-suffix.length());
                verified = true;
            }
        }
        legacyReady = !verified && validLegacy();
        if (verified && Files.isRegularFile(directory.resolve("report.json"))) {
            try { diagnostics(JSON.readTree(directory.resolve("report.json").toFile())); }
            catch (IOException ignored) { /* A missing diagnostic must not block a verified map. */ }
        }
    }

    private void watch() throws InterruptedException {
        String observed = null;
        long changed = 0, retryAt = 0;
        boolean initialized = false;
        do {
            boolean sampled = false;
            try {
                if (!initialized) {
                    readCache();
                    initialized = true;
                }
                if (queued) {
                    acceptRequest();
                    retryAt = 0;
                }
                Path game = locate(configured,manual);
                source = game;
                if (game == null) {
                    observed = null;
                    stage("missing");
                    status = 404;
                    continue;
                }
                if (steamWriting(game)) {
                    stage("steam");
                    status = 202;
                    observed = null;
                    waiting = false;
                    continue;
                }
                String key = fingerprint(game);
                sampled = true;
                long now = TimeUnit.NANOSECONDS.toMillis(System.nanoTime());
                if (!key.equals(observed)) {
                    observed = key;
                    changed = now;
                    retryAt = 0;
                    waiting = false;
                    reason = "";
                }
                if (!forced && key.equals(cachedKey)) {
                    status = 200;
                    continue;
                }
                if (now < retryAt || (waiting && activeTrip())) continue;
                status = 202;
                if (now - changed < quietMillis) {
                    stage("settling");
                    continue;
                }
                reason = "";
                stage("archives");
                prepare(game,key);
                status = 200;
                if (!failedDlc.isEmpty()) retryAt = deadline();
            } catch (InterruptedException stopped) {
                throw stopped;
            } catch (Exception failure) {
                if (Thread.currentThread().isInterrupted()) return;
                reason = failure instanceof AccessDeniedException ? "ACCESS_DENIED" :
                        reason.isEmpty() ? "BUILD_FAILED" : reason;
                status = 503;
                if (TimeUnit.NANOSECONDS.toMillis(System.nanoTime()) >= retryAt)
                    LoggerFactory.getLogger(RouteMaps.class).warn("RouteProbe", failure);
                retryAt = deadline();
                if (!sampled) observed = null;
            }
        } while (pause());
    }

    private boolean pause() throws InterruptedException {
        if (pollMillis == 0) return false;
        Thread.sleep(pollMillis);
        return true;
    }

    private long deadline() {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime()) + retryMillis;
    }

    synchronized void activeTrip(boolean value) { active = value; }
    private synchronized boolean activeTrip() { return active; }
    String version() { return version; }
    String state() {
        if (status == 503 || status == 404) return "unavailable";
        if (status == 202) return "updating";
        if (!failedDlc.isEmpty()) return "partial";
        if (waiting) return "waiting";
        return "ready";
    }

    private static Path locate(String configured, String manual) {
        if (manual != null) configured = manual;
        if (configured != null && !configured.isBlank()) {
            try {
                Path path = Path.of(configured).toAbsolutePath();
                if (Files.isRegularFile(path.resolve("base_map.scs"))) return path;
            } catch (InvalidPathException ignored) { }
        }
        if (manual != null) return null;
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

    private static boolean steamWriting(Path game) throws IOException {
        Path common = game.getParent();
        if (common == null || common.getParent() == null || !"common".equalsIgnoreCase(common.getFileName().toString()))
            return false;
        Path staging = common.getParent().resolve("downloading/227300");
        if (!Files.isDirectory(staging)) return false;
        try (var files = Files.list(staging)) { return files.findAny().isPresent(); }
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

    private void prepare(Path game, String key) throws Exception {
        Files.createDirectories(directory);
        Path pending = directory.resolve("pending.json");
        Path pendingStamp = directory.resolve("pending.txt");
        if (!forced && Files.isRegularFile(pending, LinkOption.NOFOLLOW_LINKS) && Files.isRegularFile(pendingStamp)
                && Files.readString(pendingStamp).equals(key + " " + digest(pending))) {
            if (steamWriting(game) || !key.equals(fingerprint(game))) throw new IOException("Game changed before activation");
            synchronized (this) {
                if (Thread.currentThread().isInterrupted()) throw new InterruptedException();
                if (queued) return;
                waiting = active && (verified || legacyReady);
                if (!waiting) publish(pending, pendingStamp, key);
            }
            return;
        }
        forced = false;
        Path work = Files.createTempDirectory(directory, "build-");
        try {
            try { generator.run(probe, game, work); }
            finally {
                stage("validating");
                if (Files.isRegularFile(work.resolve("report.json")))
                    diagnostics(JSON.readTree(work.resolve("report.json").toFile()));
            }
            Path candidate = work.resolve(FILE);
            var report = JSON.readTree(work.resolve("report.json").toFile());
            var failures = failedDlc;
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
            if (steamWriting(game) || !key.equals(fingerprint(game))) throw new IOException("Game changed during extraction");
            synchronized (this) {
                if (queued || Thread.currentThread().isInterrupted()) return;
                waiting = active && (verified || legacyReady);
                if (waiting) {
                    replace(candidate, pending);
                    replace(version, pendingStamp);
                } else publish(candidate, version, candidateKey);
            }
        } finally {
            Path report = work.resolve("report.json");
            if (Files.isRegularFile(report, LinkOption.NOFOLLOW_LINKS)) replace(report, directory.resolve("report.json"));
            for (String name : new String[]{FILE,"version.txt","overview.local.svg","progress.json"})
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

    private void publish(Path candidate, Path stamp, String key) throws IOException {
        replace(candidate, directory.resolve(FILE));
        verified = true;
        served = directory.resolve(FILE);
        version = java.util.UUID.randomUUID().toString();
        replace(stamp, directory.resolve("version.txt"));
        cachedKey = key;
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

    private void diagnostics(com.fasterxml.jackson.databind.JsonNode report) {
        if (report == null) return;
        var dlc = report.path("dlc");
        var names = new ArrayList<String>();
        for (var entry : dlc.path("loaded")) names.add(entry.asText());
        loaded = List.copyOf(names);
        var failures = new ArrayList<String>();
        dlc.path("failed").fieldNames().forEachRemaining(name -> {
            if (name.matches("(?i)dlc_[a-z0-9_]+[.]scs")) failures.add(name);
        });
        failedDlc = List.copyOf(failures);
        reason = report.path("reason").asText("");
    }

    void readProgress(Path file) {
        try {
            if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS) || Files.size(file)>512) return;
            var data = JSON.readTree(file.toFile());
            if (data == null) return;
            String name = data.path("stage").asText();
            if (!Set.of("archives","sectors","links","assets","routing","output").contains(name)) return;
            int done = data.path("processed").asInt(), total = data.path("total").asInt();
            if (done >= 0 && done <= total) progress = new Progress(name,done,total);
        } catch (IOException ignored) { /* The worker may be writing the next sample. */ }
    }

    private void generate(Path probe, Path game, Path work) throws Exception {
        var builder = new ProcessBuilder(probe.resolve("node.exe").toString(), probe.resolve("probe.cjs").toString(),
                game.toString(), "--en", "--embedded").directory(work.toFile())
                .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD);
        builder.environment().remove("NODE_OPTIONS");
        var process = builder.start();
        try {
            long start = System.nanoTime();
            while (!process.waitFor(250,TimeUnit.MILLISECONDS)) {
                if (System.nanoTime()-start > TimeUnit.MINUTES.toNanos(15))
                    throw new IOException("RouteProbe timed out");
                readProgress(work.resolve("progress.json"));
            }
            if (process.exitValue() != 0)
                throw new IOException("RouteProbe failed or timed out");
        } finally {
            if (process.isAlive()) process.destroyForcibly().waitFor();
        }
    }

    @Override public synchronized void close() {
        if (worker != null) worker.interrupt();
    }
}
