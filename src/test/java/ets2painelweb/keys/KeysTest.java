package ets2painelweb.keys;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

class KeysTest {

    static final class FakeSender implements KeySender {
        final List<Integer> pressed = new ArrayList<>();
        String foreground = "eurotrucks2";
        @Override public void pressAndRelease(int scancode, int holdMs, int pauseAfterReleaseMs) { pressed.add(scancode); }
        @Override public String foregroundProcessNameLowercaseWithoutExe() { return foreground; }
    }

    @Test void queuedCommandRechecksFocus() throws Exception {
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var secondStarted = new CountDownLatch(1);
        var sender = new KeySender() {
            volatile String focus = "eurotrucks2";
            int sent;
            public String foregroundProcessNameLowercaseWithoutExe() { return focus; }
            public void pressAndRelease(int code, int hold, int pause) {
                sent++;
                entered.countDown();
                try { assertTrue(release.await(5, TimeUnit.SECONDS)); }
                catch (InterruptedException e) { throw new AssertionError(e); }
            }
        };
        var service = new GameKeyPressService(KeyActionWhitelist.defaults(), sender, true, false, 0, 0);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> service.pressIfAllowed("hazard", "127.0.0.1"));
            assertTrue(entered.await(5, TimeUnit.SECONDS));
            var second = pool.submit(() -> {
                secondStarted.countDown();
                return service.pressIfAllowed("parkbrake", "127.0.0.1");
            });
            assertTrue(secondStarted.await(5, TimeUnit.SECONDS));
            sender.focus = "explorer";
            release.countDown();
            assertEquals(GameKeyPressService.Result.OK, first.get());
            assertEquals(GameKeyPressService.Result.GAME_NOT_FOCUSED, second.get());
            assertEquals(1, sender.sent);
        }
    }

    @Test
    void redeLocal() {
        assertTrue(LocalNetworkAddresses.isLocalNetwork("127.0.0.1"));
        assertTrue(LocalNetworkAddresses.isLocalNetwork("192.168.0.10"));
        assertTrue(LocalNetworkAddresses.isLocalNetwork("10.1.2.3"));
        assertTrue(LocalNetworkAddresses.isLocalNetwork("172.16.0.1"));
        assertTrue(LocalNetworkAddresses.isLocalNetwork("172.31.255.1"));
        assertTrue(LocalNetworkAddresses.isLocalNetwork("::1"));
        assertTrue(LocalNetworkAddresses.isLocalNetwork("::ffff:192.168.1.5"));
        assertFalse(LocalNetworkAddresses.isLocalNetwork("172.32.0.1"));
        assertFalse(LocalNetworkAddresses.isLocalNetwork("8.8.8.8"));
        assertFalse(LocalNetworkAddresses.isLocalNetwork("2001:db8::1"));
        assertFalse(LocalNetworkAddresses.isLocalNetwork("exemplo.com"));
        assertFalse(LocalNetworkAddresses.isLocalNetwork(""));
        assertFalse(LocalNetworkAddresses.isLocalNetwork((String) null));
    }

    @Test
    void mapaPadraoComAsTeclasDoJogo() {
        KeyActionWhitelist m = KeyActionWhitelist.defaults();
        assertEquals(0x39, m.find("parkbrake").orElseThrow().scancode());
        assertEquals(0x1C, m.find("OK").orElseThrow().scancode());
        assertTrue(m.find("format-c").isEmpty());
        assertEquals(0x1A, m.find("turnleft").orElseThrow().scancode());
        assertEquals(0x1B, m.find("turnright").orElseThrow().scancode());
        assertEquals(10, m.all().size());
    }

    @Test
    void carregaKeysJson(@TempDir Path dir) throws IOException {
        Path f = dir.resolve("keys.json");
        Files.writeString(f, "{\"acoes\":{\"hazard\":{\"scancode\":\"0x22\",\"tecla\":\"G\"}}}");
        KeyActionWhitelist m = KeyActionWhitelist.load(f);
        assertEquals(0x22, m.find("hazard").orElseThrow().scancode());
        assertTrue(m.find("parkbrake").isEmpty());
        Files.writeString(f, "{\"acoes\":{\"hazard\":{\"scancode\":\"xyz\"}}}");
        assertThrows(IOException.class, () -> KeyActionWhitelist.load(f));
        assertEquals(10, KeyActionWhitelist.load(dir.resolve("nao-existe.json")).all().size());
    }

    @Test
    void regrasDoServico() {
        FakeSender s = new FakeSender();
        GameKeyPressService k = new GameKeyPressService(KeyActionWhitelist.defaults(), s, true, false, 0, 0);
        assertEquals(GameKeyPressService.Result.OK, k.pressIfAllowed("hazard", "192.168.0.20"));
        assertEquals(List.of(0x21), s.pressed);
        assertEquals(GameKeyPressService.Result.FORBIDDEN, k.pressIfAllowed("hazard", "8.8.8.8"));
        assertEquals(GameKeyPressService.Result.UNKNOWN_ACTION, k.pressIfAllowed("del", "127.0.0.1"));
        s.foreground = "chrome";
        assertEquals(GameKeyPressService.Result.GAME_NOT_FOCUSED, k.pressIfAllowed("hazard", "127.0.0.1"));
        s.foreground = "amtrucks";
        assertEquals(GameKeyPressService.Result.OK, k.pressIfAllowed("parkbrake", "127.0.0.1"));
        assertEquals(List.of(0x21, 0x39), s.pressed);
    }

    @Test
    void structuredEventsAndConsoleLinesAgreeForEveryOutcome() {
        FakeSender sender = new FakeSender();
        var service = new GameKeyPressService(KeyActionWhitelist.defaults(), sender, true, false, 0, 0);
        List<GameKeyPressService.KeyEvent> events = new ArrayList<>();
        List<String> lines = new ArrayList<>();
        service.addKeyEventListener(events::add);
        service.addKeyPressLogListener(lines::add);
        service.pressIfAllowed("hazard", "127.0.0.1");
        service.pressIfAllowed("hazard", "8.8.8.8");
        service.pressIfAllowed("unknown\r\nname", "127.0.0.1");
        sender.foreground = "other";
        service.pressIfAllowed("engine", "127.0.0.1");
        assertEquals(List.of(GameKeyPressService.Result.OK, GameKeyPressService.Result.FORBIDDEN,
                GameKeyPressService.Result.UNKNOWN_ACTION, GameKeyPressService.Result.GAME_NOT_FOCUSED),
                events.stream().map(GameKeyPressService.KeyEvent::result).toList());
        assertEquals(lines, events.stream().map(GameKeyPressService.KeyEvent::line).toList());
        assertTrue(lines.getFirst().endsWith("127.0.0.1  hazard [F]  ok"));
        assertTrue(lines.stream().allMatch(line -> line.lines().count() == 1));
        assertEquals(List.of(0x21), sender.pressed);
    }

    @Test
    void modoQualquerJanela() {
        FakeSender s = new FakeSender();
        s.foreground = "notepad";
        GameKeyPressService k = new GameKeyPressService(KeyActionWhitelist.defaults(), s, false, true, 0, 0);
        assertEquals(GameKeyPressService.Result.OK, k.pressIfAllowed("ok", "8.8.8.8"));
    }
}
