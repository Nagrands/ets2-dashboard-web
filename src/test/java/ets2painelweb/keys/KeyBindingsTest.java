package ets2painelweb.keys;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class KeyBindingsTest {
    @TempDir Path directory;

    @Test void editingPreservesOtherFieldsAndDoesNotMutateTheActiveMap() throws IOException {
        Path original = directory.resolve("original.json");
        Files.writeString(original, """
                {"comment":"custom","acoes":{"Hazard":{"scancode":"0x21","tecla":"F","extra":12},
                  "custom":{"scancode":28,"descricao":"custom action"}}}
                """);
        var active = KeyActionWhitelist.read(original);
        var draft = active.withKey("hazard", 0x23, "H");
        Path backup = directory.resolve("backup.json");
        draft.write(backup);
        assertEquals(0x21, active.find("hazard").orElseThrow().scancode());
        assertEquals(draft.all(), KeyActionWhitelist.read(backup).all());
        var json = new ObjectMapper().readTree(backup.toFile());
        assertEquals("custom", json.path("comment").asText());
        assertEquals(12, json.at("/acoes/Hazard/extra").asInt());
        assertEquals("0x23", json.at("/acoes/Hazard/scancode").asText());
        assertEquals("custom action", json.at("/acoes/custom/descricao").asText());
    }

    @Test void importRejectsMissingInvalidAndAmbiguousFiles() throws IOException {
        Path path = directory.resolve("keys.json");
        assertThrows(IOException.class, () -> KeyActionWhitelist.read(path));
        for (String invalid : List.of("", "{}", "{\"acoes\":[]}", "{\"acoes\":{\"x\":{\"scancode\":0}}}",
                "{\"acoes\":{\"x\":{\"scancode\":1},\"X\":{\"scancode\":2}}}",
                "{\"acoes\":{\"x\":{\"scancode\":1}}} {}")) {
            Files.writeString(path, invalid);
            assertThrows(IOException.class, () -> KeyActionWhitelist.read(path));
        }
    }

    @Test void saveAppliesOnlyAfterWriteAndKeepsRestrictions() throws IOException {
        var sender = new KeysTest.FakeSender();
        var original = KeyActionWhitelist.defaults();
        var service = new GameKeyPressService(original, sender, true, false, 0, 0);
        var draft = original.withKey("hazard", 0x23, "H");
        Path file = directory.resolve("keys.json");
        original.write(file);
        assertThrows(IOException.class, () -> service.saveBindings(file.resolve("impossible"), draft));
        assertSame(original, service.whitelist());
        service.saveBindings(file, draft);
        assertEquals(draft.all(), KeyActionWhitelist.load(file).all());
        assertEquals(GameKeyPressService.Result.FORBIDDEN, service.pressIfAllowed("hazard", "8.8.8.8"));
        assertEquals(GameKeyPressService.Result.UNKNOWN_ACTION, service.pressIfAllowed("other", "127.0.0.1"));
        sender.foreground = "other";
        assertEquals(GameKeyPressService.Result.GAME_NOT_FOCUSED, service.pressIfAllowed("hazard", "127.0.0.1"));
        sender.foreground = "eurotrucks2";
        service.pressIfAllowed("hazard", "127.0.0.1");
        service.saveBindings(file, KeyActionWhitelist.defaults());
        service.pressIfAllowed("hazard", "127.0.0.1");
        assertEquals(List.of(0x23, 0x21), sender.pressed);
    }
}
