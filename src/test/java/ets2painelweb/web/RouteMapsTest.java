package ets2painelweb.web;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

class RouteMapsTest {
    @TempDir Path home;
    private static final String GRAPH = """
        {"format":3,"nodes":[["a",[0,0,0]],["b",[1,0,0]]],"edges":[{"a":"a","b":"b","metres":1,"seconds":1}],
        "depots":[{"city":"test","company":"test","ids":["a"]}],"sample":[["a","b"]]}
        """;

    private void setup() throws Exception {
        Files.createDirectories(home.resolve("route-probe"));
        Files.writeString(home.resolve("route-probe/probe.cjs"), "test");
        for (String f : new String[]{"base_map","base","base_share","def"}) Files.writeString(home.resolve(f+".scs"),f);
    }

    private static void result(Path work, String data) throws Exception {
        Path file = Files.writeString(work.resolve("network.local.json"),data);
        Files.writeString(work.resolve("report.json"), """
            {"assets":{"archives":4},"status":"DECODED","stage":"complete","routing":{"status":"SAMPLE_FOUND"},"cacheBytes":%d}
            """.formatted(Files.size(file)));
    }

    private void finish(RouteMaps maps, int status) throws Exception {
        maps.start(home.toString());
        for (int i=0; i<500 && maps.status()==202; i++) Thread.sleep(10);
        assertEquals(status,maps.status());
    }

    @Test void buildsOnceReusesAndRepairsCorruption() throws Exception {
        setup();
        var count = new AtomicInteger();
        RouteMaps.Generator generator = (probe, game, work) -> {
            count.incrementAndGet();
            result(work,GRAPH);
        };
        var first = new RouteMaps(home,generator);
        finish(first,200);
        assertEquals(GRAPH,Files.readString(first.current()));
        finish(new RouteMaps(home,generator),200);
        assertEquals(1,count.get());
        Files.writeString(first.current(),"broken");
        finish(new RouteMaps(home,generator),200);
        assertEquals(2,count.get());
        Files.writeString(home.resolve("def.scs"),"new version");
        var failed = new RouteMaps(home,(p,g,w)->result(w,"{}"));
        finish(failed,503);
        assertEquals(GRAPH,Files.readString(failed.current()));
    }

    private static void markPartial(Path w) throws Exception {
        var report = w.resolve("report.json");
        Files.writeString(report,Files.readString(report).replaceFirst("[{]",
                "{\"dlc\":{\"failed\":{\"dlc_east.scs\":\"INVALID_DATA\"}},"));
    }

    private static void await(java.util.function.BooleanSupplier condition) throws Exception {
        for (int i=0; i<500; i++) {
            if (condition.getAsBoolean()) return;
            Thread.sleep(10);
        }
        fail("Timed out waiting for map worker");
    }

    @Test void manualFolderDoesNotSilentlyFallBackToAnotherInstallation() throws Exception {
        setup();
        try (var maps = new RouteMaps(home,(p,g,w) -> result(w,GRAPH),10,20,120)) {
            maps.start(home.toString(),home.resolve("missing").toString());
            await(() -> maps.status()==404);
            assertNull(maps.current());
            maps.rebuild(home.toString(),null);
            await(() -> maps.status()==200);
            assertEquals(home,maps.snapshot().game());
        }
    }

    @Test void restoredTripHoldsCachedMapBeforeFirstDownload() throws Exception {
        setup();
        finish(new RouteMaps(home,(p,g,w) -> result(w,GRAPH)),200);
        try (var maps = new RouteMaps(home,(p,g,w) -> result(w,GRAPH.replace("test","next")),10,30,120)) {
            maps.start(home.toString());
            await(() -> maps.status()==200);
            maps.activeTrip(true);
            Files.writeString(home.resolve("dlc_balt.scs"), "installed");
            await(() -> maps.state().equals("waiting"));
            assertEquals(GRAPH,Files.readString(maps.current()));
            maps.activeTrip(false);
            await(() -> maps.state().equals("ready"));
            assertTrue(Files.readString(maps.current()).contains("next"));
        }
    }

    @Test void manualBuildWaitsForTripEvenWithUnchangedArchives() throws Exception {
        setup();
        var count = new AtomicInteger();
        try (var maps = new RouteMaps(home,(p,g,w) -> {
            result(w,GRAPH.replace("test","map"+count.incrementAndGet()));
        },10,20,120)) {
            maps.start(home.toString());
            await(() -> maps.status()==200);
            maps.activeTrip(true);
            maps.rebuild(home.toString(),null);
            await(() -> maps.state().equals("waiting"));
            assertTrue(Files.readString(maps.current()).contains("map1"));
            maps.activeTrip(false);
            await(() -> maps.state().equals("ready"));
            assertTrue(Files.readString(maps.current()).contains("map2"));
            assertEquals(2,count.get());
        }
    }

    @Test void progressIgnoresTornWritesAndInvalidCounts() throws Exception {
        var maps = new RouteMaps(home);
        Path file = home.resolve("progress.json");
        maps.readProgress(Files.writeString(file,"""
                {"stage":"sectors","processed":25,"total":100}
                """));
        maps.readProgress(Files.writeString(file,"{"));
        maps.readProgress(Files.writeString(file,"""
                {"stage":"sectors","processed":101,"total":100}
                """));
        assertEquals(new MapControl.Progress("sectors",25,100),maps.snapshot().progress());
    }

    @Test void waitsForSteamStagingToClear() throws Exception {
        setup();
        Path game = Files.createDirectories(home.resolve("steamapps/common/Euro Truck Simulator 2"));
        for (String file : new String[]{"base_map.scs","base.scs","base_share.scs","def.scs"})
            Files.copy(home.resolve(file),game.resolve(file));
        Path staging = Files.createDirectories(home.resolve("steamapps/downloading/227300"));
        Path download = Files.writeString(staging.resolve("def.scs"), "updating");
        var builds = new AtomicInteger();
        try (var maps = new RouteMaps(home,(p,g,w) -> {
            builds.incrementAndGet();
            result(w,GRAPH);
        },10,40,120)) {
            maps.start(game.toString());
            Thread.sleep(150);
            assertEquals(0,builds.get());
            Files.delete(download);
            await(() -> maps.status()==200);
            assertEquals(1,builds.get());
        }
    }

    @Test void coalescesSteamWritesAndPublishesOnlyAfterTrip() throws Exception {
        setup();
        var builds = new AtomicInteger();
        try (var maps = new RouteMaps(home,(p,g,w) -> result(w,GRAPH.replace("test","map"+builds.incrementAndGet())),
                10,100,200)) {
            maps.start(home.toString());
            await(() -> maps.status()==200);
            String version = maps.version();
            Path current = maps.current();
            maps.activeTrip(true);
            Path dlc = home.resolve("dlc_east.scs");
            for (int i=0; i<6; i++) {
                Files.writeString(dlc,"data".repeat(i+1));
                Thread.sleep(20);
            }
            await(() -> maps.state().equals("waiting"));
            assertEquals(2,builds.get());
            assertEquals(version,maps.version());
            assertTrue(Files.readString(current).contains("map1"));
            maps.activeTrip(false);
            await(() -> !version.equals(maps.version()));
            assertTrue(Files.readString(current).contains("map2"));
            assertEquals(2,builds.get());
            Files.delete(dlc);
            await(() -> maps.status()==200 && builds.get()==3);
            assertTrue(Files.readString(current).contains("map3"));
        }
    }

    @Test void discardsChangedInputsAndRetriesPartialWithoutRestart() throws Exception {
        setup();
        var builds = new AtomicInteger();
        var allowRetry = new CountDownLatch(1);
        try (var maps = new RouteMaps(home,(p,g,w) -> {
            int number = builds.incrementAndGet();
            if (number==1) Files.writeString(g.resolve("def.scs"),"new definitions");
            if (number==3) allowRetry.await();
            result(w,GRAPH.replace("test","map"+number));
            if (number==2) markPartial(w);
        },10,30,120)) {
            maps.start(home.toString());
            await(() -> maps.status()==200 && !maps.failedDlc().isEmpty());
            assertTrue(Files.readString(maps.current()).contains("map2"));
            await(() -> builds.get()==3);
            allowRetry.countDown();
            await(() -> maps.state().equals("ready"));
            assertTrue(Files.readString(maps.current()).contains("map3"));
        }
    }

    @Test void partialInstallRetriesAndCannotOverwriteACompleteGraph() throws Exception {
        setup();
        Path dlc = Files.writeString(home.resolve("dlc_east.scs"), "first");
        RouteMaps.Generator partial = (p,g,w) -> {
            result(w,GRAPH);
            markPartial(w);
        };
        var first = new RouteMaps(home,partial);
        finish(first,200);
        assertEquals(java.util.List.of("dlc_east.scs"),first.failedDlc());
        assertEquals(GRAPH,Files.readString(first.current()));
        String full = GRAPH.replace("test","full");
        var retry = new RouteMaps(home,(p,g,w)->result(w,full));
        finish(retry,200);
        assertEquals(full,Files.readString(retry.current()));
        Files.writeString(dlc,"corrupted");
        var damaged = new RouteMaps(home,partial);
        finish(damaged,200);
        assertEquals(full,Files.readString(damaged.current()));
        assertFalse(damaged.failedDlc().isEmpty());
        Files.delete(dlc);
        var removed = new RouteMaps(home,(p,g,w)->result(w,GRAPH));
        finish(removed,200);
        assertEquals(GRAPH,Files.readString(removed.current()));
        Files.writeString(dlc,"new installation");
        var added = new RouteMaps(home,(p,g,w)->result(w,full));
        finish(added,200);
        assertEquals(full,Files.readString(added.current()));
    }

    @Test void stagesReplacementWhilePreviousMapIsServed() throws Exception {
        setup();
        finish(new RouteMaps(home,(p,g,w)->result(w,GRAPH)),200);
        Files.writeString(home.resolve("base_map.scs"),"updated sectors");
        var gate = new CountDownLatch(1);
        var started = new CountDownLatch(1);
        String next = GRAPH.replace("test","new");
        var refresh = new RouteMaps(home,(p,g,w)->{ started.countDown(); gate.await(); result(w,next); });
        refresh.start(home.toString());
        assertTrue(started.await(5,java.util.concurrent.TimeUnit.SECONDS));
        assertEquals(GRAPH,Files.readString(refresh.current()));
        refresh.activeTrip(true);
        gate.countDown();
        finish(refresh,200);
        assertEquals(GRAPH,Files.readString(refresh.current()));
        var restarted = new RouteMaps(home,(p,g,w)->fail());
        finish(restarted,200);
        assertEquals(next,Files.readString(restarted.current()));
    }

    @Test void keepsLegacyForConnectedBrowsers() throws Exception {
        setup();
        var legacy = Files.writeString(home.resolve("network.local.json"),GRAPH);
        var gate = new CountDownLatch(1);
        var maps = new RouteMaps(home,(p,g,w)->{ gate.await(); result(w,GRAPH); });
        maps.start(home.toString());
        for (int i=0; i<500 && maps.current()==null; i++) Thread.sleep(10);
        assertEquals(202,maps.status());
        assertEquals(legacy,maps.current());
        maps.activeTrip(true);
        gate.countDown();
        finish(maps,200);
        assertEquals(legacy,maps.current());
        assertEquals(GRAPH,Files.readString(legacy));
        var restarted = new RouteMaps(home,(p,g,w)->fail());
        finish(restarted,200);
        assertEquals(home.resolve("maps/ets2/network.local.json"),restarted.current());
    }
}
