package ets2painelweb.web;

import ets2painelweb.telemetry.TelemetrySampler;
import org.junit.jupiter.api.Test;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import static org.junit.jupiter.api.Assertions.*;

class TelemetryClientTest {
    @Test void delayedSocketDoesNotBlockOthersOrAccumulateResponses() throws Exception {
        var reads = new AtomicInteger();
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var sent = new LinkedBlockingQueue<Integer>();
        var received = new LinkedBlockingQueue<Integer>();
        var failures = new AtomicInteger();
        try (var sampler = new TelemetrySampler(() -> String.valueOf(reads.incrementAndGet()), () -> 30)) {
            var slow = new TelemetryClient(sampler, (json, callback) -> {
                entered.countDown();
                try { release.await(3, TimeUnit.SECONDS); }
                catch (InterruptedException e) { throw new AssertionError(e); }
                sent.add(Integer.valueOf(json));
                callback.writeSuccess();
            }, failures::incrementAndGet);
            var fast = new TelemetryClient(sampler, (json, callback) -> {
                received.add(Integer.valueOf(json));
                callback.writeSuccess();
            }, failures::incrementAndGet);
            slow.request();
            assertTrue(entered.await(2, TimeUnit.SECONDS));
            for (int i = 0; i < 50; i++) slow.request();
            int latest = 0;
            for (int i = 0; i < 5; i++) {
                fast.request();
                Integer sample = received.poll(1, TimeUnit.SECONDS);
                assertNotNull(sample);
                assertTrue(sample > latest);
                latest = sample;
            }
            assertTrue(sent.isEmpty());
            release.countDown();
            assertEquals(1, sent.poll(1, TimeUnit.SECONDS));
            assertTrue(sent.poll(1, TimeUnit.SECONDS) >= latest);
            assertNull(sent.poll(120, TimeUnit.MILLISECONDS));
            assertEquals(0, failures.get());
        } finally { release.countDown(); }
    }

    @Test void failedWriteClosesOnceAndStopsRequests() throws Exception {
        var closed = new CountDownLatch(1);
        var writes = new AtomicInteger();
        try (var sampler = new TelemetrySampler(() -> "{}", () -> 30)) {
            var client = new TelemetryClient(sampler, (json, callback) -> {
                writes.incrementAndGet();
                callback.writeFailed(new java.io.IOException());
            }, closed::countDown);
            client.request();
            assertTrue(closed.await(2, TimeUnit.SECONDS));
            client.request();
            assertEquals(1, writes.get());
        }
    }
}
