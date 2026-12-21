package ets2painelweb.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import ets2painelweb.keys.LocalNetworkAddresses;
import io.javalin.Javalin;
import io.javalin.http.Context;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** One in-memory itinerary per game server. No user-supplied filesystem paths. */
final class RouteAdvisor {
    private static final ObjectMapper JSON = new ObjectMapper();
    private final RouteMaps maps;
    private long revision;
    private boolean delivery;
    private String speaker = "", preferred = "";
    private long expires, preferredUntil;
    private List<String> stops = List.of();

    RouteAdvisor(RouteMaps maps) {
        this.maps = maps;
    }

    void register(Javalin app) {
        app.get("/api/route/map", ctx -> {
            if (!allowed(ctx)) return;
            synchronized (maps) {
                Path network = maps.current();
                if (network == null || !Files.isRegularFile(network, LinkOption.NOFOLLOW_LINKS)) {
                    int status = maps.status();
                    ctx.status(status == 200 ? 404 : status);
                    if (status == 202) ctx.json(maps.progress());
                    return;
                }
                ctx.header("X-Map-Version",maps.version());
                ctx.contentType("application/json").result(Files.newInputStream(network));
            }
        });
        app.post("/api/route/voice", ctx -> {
            if (allowed(ctx)) voice(ctx);
        });
        app.get("/api/route/plan", ctx -> {
            if (allowed(ctx)) read(ctx);
        });
        app.post("/api/route/plan", ctx -> {
            if (allowed(ctx)) update(ctx);
        });
    }

    // A tab may speak for four seconds from the start of its request.
    // Wait five seconds before takeover if it cannot acknowledge a handoff.
    private synchronized void voice(Context ctx) {
        String id = ctx.header("X-Voice-Id");
        String action = ctx.header("X-Voice-Mode");
        if (id == null || !id.matches("[0-9a-f]{32}") ||
                !List.of("claim","active","backup","off").contains(action == null ? "" : action)) {
            ctx.status(400);
            return;
        }
        long now = System.nanoTime();
        if (now - expires >= 0) speaker = "";
        if (now - preferredUntil >= 0) preferred = "";
        if ("claim".equals(action) || ("active".equals(action) && preferred.isEmpty())) preferred = id;
        if (id.equals(preferred)) {
            if ("off".equals(action) || "backup".equals(action)) preferred = "";
            else preferredUntil = now + 5_000_000_000L;
        }
        boolean eligible = !"off".equals(action) && (preferred.isEmpty() || preferred.equals(id));
        if (eligible && (speaker.isEmpty() || speaker.equals(id))) {
            speaker = id;
            expires = now + 5_000_000_000L;
        } else if (speaker.equals(id)) {
            speaker = "";
        }
        ctx.json(Map.of("active",speaker.equals(id)));
    }

    private boolean allowed(Context ctx) {
        ctx.header("Cache-Control", "no-store");
        String origin = ctx.header("Origin");
        if (!LocalNetworkAddresses.isLocalNetwork(ctx.ip()) || !"1".equals(ctx.header("X-Dashboard"))
                || (origin != null && !origin.equalsIgnoreCase(ctx.scheme() + "://" + ctx.header("Host")))) {
            ctx.status(403);
            return false;
        }
        return true;
    }

    private synchronized void read(Context ctx) {
        ctx.json(Map.of("revision",revision,"stops",stops,"failedDlc",maps.failedDlc(),
                "mapVersion",maps.version(),"mapState",maps.state(),"delivery",delivery));
    }

    private synchronized void update(Context ctx) throws IOException {
        if (ctx.bodyAsBytes().length > 4096) { ctx.status(413); return; }
        com.fasterxml.jackson.databind.JsonNode body;
        try { body = JSON.readTree(ctx.body()); }
        catch (com.fasterxml.jackson.core.JsonProcessingException e) { ctx.status(400); return; }
        var values = body.path("stops");
        if (!values.isArray() || values.size() > 32 || !body.path("revision").isIntegralNumber()) {
            ctx.status(400);
            return;
        }
        var next = new ArrayList<String>();
        for (var item : values) {
            if (!item.isTextual() || !item.asText().matches("[0-9a-f]{1,16}")) {
                ctx.status(400);
                return;
            }
            next.add(item.asText());
        }
        synchronized (maps) {
            if (body.path("revision").asLong() != revision ||
                    (body.hasNonNull("mapVersion") && !maps.version().equals(body.path("mapVersion").asText()))) {
                ctx.status(409);
            } else {
                stops = List.copyOf(next);
                delivery = !stops.isEmpty() && body.path("delivery").asBoolean(false);
                maps.activeTrip(!stops.isEmpty());
                revision++;
            }
        }
        read(ctx);
    }
}
