package ets2painelweb.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ets2painelweb.config.AppConfig;
import ets2painelweb.keys.KeyActionWhitelist;
import ets2painelweb.keys.KeySender;
import ets2painelweb.keys.GameKeyPressService;
import ets2painelweb.telemetry.TelemetryJsonSource;
import io.javalin.testtools.JavalinTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

class WebServerTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    @TempDir
    Path home;

    String foreground = "eurotrucks2";
    int presses;

    WebServer server;

    @BeforeEach
    void setUp() throws IOException {
        Path html = home.resolve("html");
        Files.createDirectories(html.resolve("skins/teste"));
        Files.writeString(html.resolve("index.html"), "<p>versao %SERVER_VERSION%</p>");
        Files.writeString(html.resolve("skins/teste/config.json"),
                "{\"comments\":[],\"config\":{\"name\":\"teste\",\"title\":\"Teste\",\"width\":100,\"height\":50}}");
        Files.writeString(html.resolve("skins/teste/dashboard.css"), "body{}");
        Files.writeString(home.resolve("segredo.txt"), "nao pode sair");
        Files.writeString(home.resolve("Ets2TestTelemetry.json"), "{\"game\":{\"connected\":true}}");

        Properties p = new Properties();
        p.setProperty("UseTestTelemetry", "true");
        AppConfig config = AppConfig.fromProperties(home, p);
        KeySender sender = new KeySender() {
            @Override public void pressAndRelease(int scancode, int holdMs, int pauseAfterReleaseMs) { presses++; }
            @Override public String foregroundProcessNameLowercaseWithoutExe() { return foreground; }
        };
        GameKeyPressService keys = new GameKeyPressService(KeyActionWhitelist.defaults(), sender, config);
        server = new WebServer(config.htmlDir(), new TelemetryJsonSource(config), keys, "9.9.9");
    }

    @Test void countsSessionsByAddress() {
        JavalinTest.test(server.javalinForTests(), (s, c) -> {
            var http = java.net.http.HttpClient.newHttpClient();
            var uri = java.net.URI.create("ws://127.0.0.1:" + s.port() + WebServer.WS_PATH);
            var listener = new java.net.http.WebSocket.Listener() {};
            var first = http.newWebSocketBuilder().buildAsync(uri, listener).join();
            var second = http.newWebSocketBuilder().buildAsync(uri, listener).join();
            awaitCounts(1, 2);
            first.sendClose(1000, "").join();
            awaitCounts(1, 1);
            second.sendClose(1000, "").join();
            awaitCounts(0, 0);
        });
    }

    private void awaitCounts(int devices, int sessions) throws InterruptedException {
        var expected = new WebServer.Connections(devices, sessions);
        for (int i = 0; i < 100 && !server.connections().equals(expected); i++) Thread.sleep(20);
        assertEquals(expected, server.connections());
    }

    @Test
    void indexComVersao() {
        JavalinTest.test(server.javalinForTests(), (s, c) -> {
            var r = c.get("/");
            assertEquals(200, r.code());
            assertEquals("<p>versao 9.9.9</p>", r.body().string());
        });
    }

    @Test
    void listaDeSkins() {
        JavalinTest.test(server.javalinForTests(), (s, c) -> {
            JsonNode n = JSON.readTree(c.get("/config.json").body().string());
            assertEquals("teste", n.at("/skins/0/name").asText());
            assertEquals(1, n.get("skins").size());
        });
    }

    @Test
    void arquivosEstaticosSemSairDaPasta() {
        JavalinTest.test(server.javalinForTests(), (s, c) -> {
            var css = c.get("/skins/teste/dashboard.css");
            assertEquals(200, css.code());
            assertTrue(css.header("Content-Type").startsWith("text/css"));
            assertEquals(404, c.get("/skins/../../segredo.txt").code());
            assertEquals(404, c.get("/skins/%2e%2e/%2e%2e/segredo.txt").code());
            assertEquals(404, c.get("/nao-existe.js").code());
        });
    }

    @Test
    void telemetriaDoArquivoDeTeste() {
        JavalinTest.test(server.javalinForTests(), (s, c) -> {
            var r = c.get(WebServer.TELEMETRY_PATH);
            assertEquals(200, r.code());
            assertTrue(JSON.readTree(r.body().string()).at("/game/connected").asBoolean());
            assertEquals(200, c.post(WebServer.TELEMETRY_PATH).code());
        });
    }

    @Test
    void botoes() {
        JavalinTest.test(server.javalinForTests(), (s, c) -> {
            JsonNode ping = JSON.readTree(c.get("/api/keys/ping").body().string());
            assertTrue(ping.get("ok").asBoolean());
            assertTrue(ping.get("jogoEmFoco").asBoolean());

            assertEquals(200, c.get("/api/keys/hazard").code());
            assertEquals(1, presses);
            assertEquals(404, c.get("/api/keys/rm-rf").code());

            foreground = "explorer";
            var r = c.get("/api/keys/hazard");
            assertEquals(409, r.code());
            assertFalse(JSON.readTree(r.body().string()).get("ok").asBoolean());
            assertEquals(1, presses);

            assertEquals(404, c.get("/api/outra-coisa").code());
        });
    }

    @Test
    void routePlanIsSharedAndRejectsStaleWrites() throws Exception {
        Files.writeString(home.resolve("network.local.json"),"{\"format\":3}");
        JavalinTest.test(server.javalinForTests(), (app, c) -> {
            var client = java.net.http.HttpClient.newHttpClient();
            String base = "http://127.0.0.1:" + app.port() + "/api/route/";
            var response = java.net.http.HttpResponse.BodyHandlers.ofString();
            var map = java.net.http.HttpRequest.newBuilder(java.net.URI.create(base+"map"));
            assertEquals(403,client.send(map.build(),response).statusCode());
            assertEquals(200,client.send(map.header("X-Dashboard","1").build(),response).statusCode());
            var voice = java.net.http.HttpRequest.newBuilder(java.net.URI.create(base+"voice"))
                    .POST(java.net.http.HttpRequest.BodyPublishers.noBody()).header("X-Dashboard","1");
            assertEquals(400,client.send(voice.build(),response).statusCode());
            for (String step : java.util.List.of("a backup true","b claim false","a backup false",
                    "b active true","b off false","a backup true")) {
                String[] parts = step.split(" ");
                var req = voice.setHeader("X-Voice-Id",parts[0].repeat(32))
                        .setHeader("X-Voice-Mode",parts[1]).build();
                assertEquals(parts[2],JSON.readTree(client.send(req,response).body()).path("active").asText());
            }
            var plan = java.net.http.HttpRequest.newBuilder(java.net.URI.create(base+"plan"))
                    .header("X-Dashboard","1");
            var staleMap = plan.POST(java.net.http.HttpRequest.BodyPublishers.ofString(
                    "{\"revision\":0,\"stops\":[\"a1\"],\"mapVersion\":\"obsolete\"}")).build();
            assertEquals(409,client.send(staleMap,response).statusCode());
            var set = plan.POST(java.net.http.HttpRequest.BodyPublishers.ofString(
                    "{\"revision\":0,\"stops\":[\"a1\",\"b2\"]}")).build();
            assertEquals(200,client.send(set,response).statusCode());
            var conflict = client.send(set,response);
            assertEquals(409,conflict.statusCode());
            assertEquals("b2",JSON.readTree(conflict.body()).at("/stops/1").asText());
            assertEquals(400,client.send(plan.POST(java.net.http.HttpRequest.BodyPublishers.ofString(
                    "{\"revision\":1,\"stops\":[\"../\"]}")).build(),response).statusCode());
            assertEquals(403,client.send(plan.GET().header("Origin","https://example.org").build(),response).statusCode());
        });
    }
}
