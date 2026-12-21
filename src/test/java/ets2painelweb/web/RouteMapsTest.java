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

    @Test void partialInstallRetriesAndCannotOverwriteACompleteGraph() throws Exception {
        setup();
        Path dlc = Files.writeString(home.resolve("dlc_east.scs"), "first");
        RouteMaps.Generator partial = (p,g,w) -> {
            result(w,GRAPH);
            var report = w.resolve("report.json");
            Files.writeString(report,Files.readString(report).replaceFirst("[{]",
                    "{\"dlc\":{\"failed\":{\"dlc_east.scs\":\"INVALID_DATA\"}},"));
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
        gate.countDown();
        finish(maps,200);
        assertEquals(legacy,maps.current());
        assertEquals(GRAPH,Files.readString(legacy));
        var restarted = new RouteMaps(home,(p,g,w)->fail());
        finish(restarted,200);
        assertEquals(home.resolve("maps/ets2/network.local.json"),restarted.current());
    }
}
