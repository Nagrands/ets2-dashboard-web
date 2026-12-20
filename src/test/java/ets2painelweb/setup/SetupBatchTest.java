package ets2painelweb.setup;

import java.nio.file.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static ets2painelweb.setup.PluginInstaller.*;
import static org.junit.jupiter.api.Assertions.*;

class SetupBatchTest {
    @TempDir Path home;

    @Test void installsOnceWithoutElevationAndSkipsCurrent() throws Exception {
        Path game=home.resolve("Steam & O'Brien Игры");
        Files.createDirectories(game.resolve("bin/win_x64"));
        Files.createFile(game.resolve("base.scs"));
        Files.createFile(game.resolve("bin/win_x64/eurotrucks2.exe"));
        Path source=Files.writeString(home.resolve(DLL_NAME),"test");
        var batch=new SetupBatch(source,script -> fail("unexpected elevation"));
        batch.plugin(Game.ETS2,game);
        Path dll=pluginDllInsideGame(game);
        assertEquals("test", Files.readString(dll));
        var old=Files.getLastModifiedTime(dll);
        batch.plugin(Game.ETS2,game);
        assertEquals(old, Files.getLastModifiedTime(dll));
        batch.plugin(Game.ATS,game);
        var errors=batch.run();
        assertNull(errors.get(0));
        assertNull(errors.get(1));
        assertNotNull(errors.get(2));
        assertFalse(SetupBatch.copyScript(source,dll).contains("O'Brien"));
    }

    @Test void onePromptReportsEachFailureAndDistinguishesCancellation() {
        var calls=new AtomicInteger();
        var rule=new LocalSubnetFirewallRule(25555);
        var batch=new SetupBatch(home,script -> {
            calls.incrementAndGet();
            assertTrue(script.contains("LocalSubnet"));
            assertTrue(script.contains("25555"));
            assertTrue(script.contains("$rule.Protocol=6"));
            return SetupBatch.COMPLETE | 5 | (32<<8);
        });
        batch.firewall(rule);
        batch.firewall(rule);
        var failures=batch.run();
        assertEquals(1,calls.get());
        assertNotEquals(failures.get(0),failures.get(1));
        var cancelled=new SetupBatch(home,script -> 1223);
        cancelled.firewall(rule);
        var startup=new SetupBatch(home,script -> 1);
        startup.firewall(rule);
        assertNotEquals(cancelled.run().getFirst(),startup.run().getFirst());
    }
}
