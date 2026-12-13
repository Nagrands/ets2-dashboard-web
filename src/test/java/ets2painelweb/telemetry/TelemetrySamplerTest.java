package ets2painelweb.telemetry;

import java.util.concurrent.atomic.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TelemetrySamplerTest {
    @Test void sharesSnapshotsAndAppliesLiveLimits() {
        var clock = new AtomicLong();
        var reads = new AtomicInteger();
        var rate = new AtomicInteger(60);
        try (var sampler = new TelemetrySampler(() -> "" + reads.incrementAndGet(), rate::get, clock::get)) {
            for (int i = 0; i < 5; i++) assertEquals("1", sampler.next(0).join().json());
            clock.set(20_000_000);
            assertEquals("2", sampler.next(1).join().json());
            rate.set(20);
            clock.set(40_000_000);
            assertEquals("2", sampler.next(0).join().json());
            rate.set(60);
            assertEquals("3", sampler.next(0).join().json());
            var waiting = sampler.next(3);
            assertSame(waiting, sampler.next(3));
            assertEquals("4", waiting.join().json());
            assertEquals(4, reads.get());
        }
    }
}
