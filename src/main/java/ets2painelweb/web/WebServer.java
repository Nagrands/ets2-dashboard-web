package ets2painelweb.web;

import static ets2painelweb.Language.tr;

import ets2painelweb.catalog.PanelCatalog;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import ets2painelweb.config.AppConfig;
import ets2painelweb.keys.GameKeyPressService;
import ets2painelweb.telemetry.TelemetryJsonSource;
import ets2painelweb.telemetry.TelemetrySampler;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntSupplier;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.HttpStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;

public final class WebServer implements AutoCloseable {

    private final RouteMaps maps;
    private final boolean ownsMaps;
    private static final Logger LOG = LoggerFactory.getLogger(WebServer.class);
    private static final ObjectMapper JSON = new ObjectMapper();

    public static final String TELEMETRY_PATH = "/api/ets2/telemetry";
    public static final String WS_PATH = "/api/ws";
    public static final String KEYS_PING_PATH = "/api/keys/ping";
    public static final String KEY_PRESS_PATH = "/api/keys/{action}";
    public static final String SKIN_LIST_PATH = "/config.json";
    public static final String INDEX_VERSION_PLACEHOLDER = "%SERVER_VERSION%";

    private static final Map<String, String> MIME = Map.ofEntries(
            Map.entry("html", "text/html; charset=utf-8"),
            Map.entry("htm", "text/html; charset=utf-8"),
            Map.entry("css", "text/css; charset=utf-8"),
            Map.entry("js", "application/javascript; charset=utf-8"),
            Map.entry("json", "application/json; charset=utf-8"),
            Map.entry("txt", "text/plain; charset=utf-8"),
            Map.entry("svg", "image/svg+xml"),
            Map.entry("png", "image/png"),
            Map.entry("jpg", "image/jpeg"),
            Map.entry("jpeg", "image/jpeg"),
            Map.entry("gif", "image/gif"),
            Map.entry("ico", "image/x-icon"),
            Map.entry("ttf", "font/ttf"),
            Map.entry("otf", "font/otf"),
            Map.entry("woff", "font/woff"),
            Map.entry("woff2", "font/woff2"),
            Map.entry("eot", "application/vnd.ms-fontobject"),
            Map.entry("webmanifest", "application/manifest+json"),
            Map.entry("map", "application/json"));

    private final Javalin app;
    private final Path htmlDir;
    private final TelemetrySampler sampler;
    private final GameKeyPressService keys;
    private final String version;

    public WebServer(AppConfig config, TelemetryJsonSource telemetry, GameKeyPressService keys) {
        this(config.htmlDir(), telemetry, keys, AppConfig.version());
    }

    public WebServer(Path htmlDir, TelemetryJsonSource telemetry, GameKeyPressService keys, String version) {
        this(htmlDir, telemetry, keys, version, () -> 30);
    }

    public WebServer(Path htmlDir, TelemetryJsonSource telemetry, GameKeyPressService keys, String version,
                     IntSupplier rate) {
        this(htmlDir, telemetry, keys, version, rate, null);
    }

    public WebServer(Path htmlDir, TelemetryJsonSource telemetry, GameKeyPressService keys, String version,
                     IntSupplier rate, RouteMaps shared) {
        this.htmlDir = htmlDir.toAbsolutePath().normalize();
        ownsMaps = shared == null;
        this.maps = ownsMaps ? new RouteMaps(this.htmlDir.getParent()) : shared;
        this.sampler = new TelemetrySampler(telemetry::currentJson, rate);
        this.keys = keys;
        this.version = version;
        this.app = Javalin.create(cfg -> {
            var timer = java.util.concurrent.Executors.newSingleThreadScheduledExecutor(
                    Thread.ofPlatform().daemon().name("key-release").factory());
            cfg.events.serverStarted(() -> timer.scheduleWithFixedDelay(() -> {
                try { keys.tick(); } catch (RuntimeException ex) { LOG.warn("Key release",ex); }
            },0,15,java.util.concurrent.TimeUnit.MILLISECONDS));
            cfg.events.serverStopped(() -> { timer.shutdownNow(); keys.clearPanels(); sampler.close(); });
            cfg.showJavalinBanner = false;
            cfg.http.defaultContentType = "application/json";
        });
        registerRoutes();
    }

    public Javalin javalinForTests() {
        return app;
    }

    public MapControl maps() { return maps; }

    public void prepareMap(String game, String manual) { maps.start(game,manual); }

    public void start(int port) {
        start("", port);
    }

    public void start(String ip, int port) {
        if (ip.isEmpty()) app.start(port);
        else app.start(ip, port);
        LOG.info(tr("Сервер слушает порт {}", "Listening on port {}"), port);
    }

    @Override
    public void close() {
        try { app.stop(); } finally { if (ownsMaps) maps.close(); sampler.close(); }
    }

    private void registerRoutes() {
        allowCrossOriginSoTheMenuCanTestOtherServerAddresses();
        app.options("/<path>", ctx -> ctx.status(HttpStatus.NO_CONTENT));

        registerTelemetry();
        registerCommands();
        new RouteAdvisor(maps).register(app);
        app.get("/api/<path>", ctx -> {
            ctx.status(HttpStatus.NOT_FOUND).contentType("application/json")
                    .json(java.util.Map.of("ok", false, "erro", tr("Неизвестный маршрут", "Invalid route")));
        });

        app.get("/", this::index);
        app.get(SKIN_LIST_PATH, this::skinList);
        app.get("/<path>", this::staticFile);
    }

    public record Connections(int devices, int sessions) {}
    private record Peer(java.net.SocketAddress address, TelemetryClient client) {}
    private final ConcurrentHashMap<String, Peer> clients = new ConcurrentHashMap<>();

    public Connections connections() {
        var peers = java.util.List.copyOf(clients.values());
        long devices = peers.stream().map(Peer::address)
                .filter(java.net.InetSocketAddress.class::isInstance)
                .map(a -> ((java.net.InetSocketAddress) a).getAddress()).distinct().count();
        return new Connections((int) devices, peers.size());
    }

    private void registerTelemetry() {
        app.get(TELEMETRY_PATH, this::telemetry);
        app.post(TELEMETRY_PATH, this::telemetry);
        app.ws(WS_PATH, ws -> {
            ws.onConnect(ctx -> {
                var session = ctx.session;
                session.setIdleTimeout(java.time.Duration.ofSeconds(30));
                clients.put(ctx.sessionId(), new Peer(session.getRemoteAddress(), new TelemetryClient(sampler,
                        (json, callback) -> session.getRemote().sendString(json, callback), session::close)));
            });
            ws.onClose(ctx -> {
                var peer = clients.remove(ctx.sessionId());
                if (peer != null) peer.client().disconnect();
            });
            ws.onMessage(ctx -> {
                var peer = clients.get(ctx.sessionId());
                if (peer != null) peer.client().request();
            });
        });
    }

    private void registerCommands() {
        app.post("/api/controls", ctx -> {
            String origin = ctx.header("Origin");
            if (!keys.isFromAllowedNetwork(remoteIp(ctx)) || !"1".equals(ctx.header("X-Dashboard"))
                    || (origin != null && !origin.equalsIgnoreCase(ctx.scheme()+"://"+ctx.header("Host")))) {
                ctx.status(403);
                return;
            }
            var body = JSON.readTree(ctx.body());
            String client = body.path("client").asText("");
            if (!client.matches("[a-zA-Z0-9-]{8,64}")) { ctx.status(400); return; }
            ctx.result(JSON.writeValueAsString(keys.panel(client,body.path("op").asText(),
                    body.path("id").asText(),body.path("revision").asLong(),remoteIp(ctx))));
        });
        app.get(KEYS_PING_PATH, ctx -> {
            String ip = remoteIp(ctx);
            if (!keys.isFromAllowedNetwork(ip)) {
                error(ctx, GameKeyPressService.Result.FORBIDDEN);
                return;
            }
            ObjectNode r = JSON.createObjectNode();
            r.put("ok", true);
            r.put("jogoEmFoco", keys.sendsToAnyWindow() || keys.isGameWindowInForeground());
            noCache(ctx);
            ctx.contentType("application/json").result(r.toString());
        });
        app.get(KEY_PRESS_PATH, ctx -> {
            GameKeyPressService.Result res = keys.pressIfAllowed(ctx.pathParam("action"), remoteIp(ctx));
            if (res == GameKeyPressService.Result.OK) {
                noCache(ctx);
                ctx.contentType("application/json").result("{\"ok\":true}");
            } else {
                error(ctx, res);
            }
        });
    }

    private void allowCrossOriginSoTheMenuCanTestOtherServerAddresses() {
        app.before(ctx -> {
            ctx.header("Access-Control-Allow-Origin", "*");
            ctx.header("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
            ctx.header("Access-Control-Allow-Headers", "*");
        });
    }

    private void telemetry(Context ctx) {
        noCache(ctx);
        ctx.contentType("application/json; charset=utf-8").result(sampler.next(0).join().json());
    }

    private void index(Context ctx) throws IOException {
        Path index = htmlDir.resolve("index.html");
        if (!Files.isRegularFile(index)) {
            ctx.status(HttpStatus.NOT_FOUND).result(tr("Файл index.html не найден в ", "Missing index.html in ") + htmlDir);
            return;
        }
        String html = Files.readString(index, StandardCharsets.UTF_8).replace(INDEX_VERSION_PLACEHOLDER, version);
        noCache(ctx);
        ctx.contentType("text/html; charset=utf-8").result(html);
    }

    private void skinList(Context ctx) throws IOException {
        ArrayNode skins = JSON.createArrayNode();
        for (var panel : PanelCatalog.read(htmlDir)) skins.add(panel.config());
        ObjectNode root = JSON.createObjectNode();
        root.set("skins", skins);
        noCache(ctx);
        ctx.contentType("application/json; charset=utf-8").result(root.toString());
    }

    private void staticFile(Context ctx) throws IOException {
        Path file = resolveInsideHtmlDirOrNull(ctx.path());
        if (file == null || !Files.isRegularFile(file)) {
            ctx.status(HttpStatus.NOT_FOUND).contentType("text/plain").result(tr("Не найдено", "Not found"));
            return;
        }
        String name = file.getFileName().toString();
        int dot = name.lastIndexOf('.');
        String ext = dot >= 0 ? name.substring(dot + 1).toLowerCase(Locale.ROOT) : "";
        ctx.contentType(MIME.getOrDefault(ext, "application/octet-stream"));
        alwaysRevalidateBecauseSkinsAreEditedOften(ctx);
        InputStream in = Files.newInputStream(file);
        ctx.result(in);
    }

    Path resolveInsideHtmlDirOrNull(String urlPath) {
        String p = percentDecodeKeepingPlusSigns(urlPath);
        if (p.contains("\0")) return null;
        while (p.startsWith("/")) p = p.substring(1);
        if (p.isEmpty()) return null;
        Path target = htmlDir.resolve(p).normalize();
        return target.startsWith(htmlDir) ? target : null;
    }

    private static String percentDecodeKeepingPlusSigns(String urlPath) {
        return java.net.URLDecoder.decode(urlPath.replace("+", "%2B"), StandardCharsets.UTF_8);
    }

    private static void alwaysRevalidateBecauseSkinsAreEditedOften(Context ctx) {
        ctx.header("Cache-Control", "no-cache");
    }

    private static String remoteIp(Context ctx) {
        return ctx.req().getRemoteAddr();
    }

    private static void noCache(Context ctx) {
        ctx.header("Cache-Control", "no-store, no-cache");
    }

    private static void error(Context ctx, GameKeyPressService.Result r) {
        ObjectNode n = JSON.createObjectNode();
        n.put("ok", false);
        n.put("erro", r.message());
        noCache(ctx);
        ctx.status(r.httpStatus).contentType("application/json").result(n.toString());
    }
}
