package ets2painelweb.keys;

import ets2painelweb.keys.KeyActionWhitelist.Action;
import ets2painelweb.keys.KeyActionWhitelist.Mode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class CommandTest {
    final List<Integer> events = new ArrayList<>();
    String focus = "eurotrucks2";
    final KeySender sender = new KeySender() {
        public void pressAndRelease(int key,int ms,int pause) { fail(); }
        public void change(int key, boolean down) { events.add(down ? key : -key); }
        public String foregroundProcessNameLowercaseWithoutExe() { return focus; }
    };
    Action action(String name,int scan,int mods,Mode mode) {
        return new Action(name,scan,"key","label",mode,5000,mods,true,"●","Test");
    }
    final KeyActionWhitelist catalog = KeyActionWhitelist.defaults().ordered(List.of(
            action("one",35,1,Mode.TOGGLE),action("two",22,1,Mode.HOLD),
            action("three",22,0,Mode.PRESS),action("four",22,0,Mode.TIMER)));
    final GameKeyPressService service = new GameKeyPressService(catalog,sender,true,false,50,0);
    long revision;
    Map<String,Object> send(String client,String op,String id) {
        var result = service.panel(client,op,id,revision,"127.0.0.1");
        revision = (long)result.get("revision");
        return result;
    }
    @Test void timerExpiresAndOldRequestsCannotPressReassignedKeys(@TempDir Path dir) throws Exception {
        var shortTimer = new Action("four",22,"U","Timer",Mode.TIMER,5,0,true,"","");
        service.saveBindings(dir.resolve("keys.json"),catalog.ordered(List.of(shortTimer)));
        send("a","sync","");
        send("a","down","four");
        Thread.sleep(20);
        service.tick();
        assertEquals(List.of(22,-22),events);
        service.saveBindings(dir.resolve("keys.json"),catalog);
        assertEquals("refresh",send("a","down","four").get("error"));
        assertEquals(2,events.size());
    }

    @Test void mergeModesPreserveUnrelatedCommands() {
        var incoming=catalog.ordered(List.of(action("one",33,0,Mode.PRESS),action("five",44,0,Mode.HOLD)));
        assertEquals(35,catalog.merge(incoming,false).find("one").orElseThrow().scancode());
        var updated=catalog.merge(incoming,true);
        assertEquals(33,updated.find("one").orElseThrow().scancode());
        assertEquals(5,updated.all().size());
        assertTrue(updated.find("five").isPresent());
    }

    @Test void simultaneousCommands() {
        send("a","sync",""); send("b","sync","");
        send("a","down","one");
        assertEquals("busy",send("b","down","three").get("error"));
        send("b","down","two"); send("b","up","two");
        send("a","leave","");
        assertEquals(List.of(29,35,22,-22),events);
        send("b","down","one");
        assertEquals(List.of(29,35,22,-22,-35,-29),events);
        send("b","down","one"); send("b","leave","");
        assertEquals(-29,events.getLast());
    }
    @Test void stopTimerAndReleaseOnBlur() {
        send("a","sync",""); send("b","sync","");
        send("a","down","four"); send("b","down","four");
        send("b","down","four");
        focus="other"; service.tick();
        assertEquals(List.of(22,-22,22,-22),events);
        assertEquals("focus",send("a","down","four").get("error"));
    }
    @Test void saveAndReload(@TempDir Path dir) throws Exception {
        Path file=dir.resolve("keys.json");
        catalog.write(file);
        assertEquals(catalog.all(),KeyActionWhitelist.load(file).all());
        var empty=catalog.ordered(List.of());
        send("a","sync",""); send("a","down","two");
        service.saveBindings(file,empty);
        assertEquals(List.of(29,22,-22,-29),events);
        assertTrue(KeyActionWhitelist.load(file).all().isEmpty());
        assertEquals(catalog.all(),empty.merge(catalog,false).all());
    }
}
