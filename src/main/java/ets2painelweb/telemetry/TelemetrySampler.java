package ets2painelweb.telemetry;

import java.util.concurrent.*;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/** Demand-driven sampling. Idle clients keep no periodic work alive. */
public final class TelemetrySampler implements AutoCloseable {
    public record Sample(long sequence, String json) {}

    private final Supplier<String> read;
    private final IntSupplier rate;
    private final LongSupplier clock;
    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor(
            Thread.ofPlatform().daemon().name("telemetry").factory());
    private Sample latest;
    private long sampledAt;
    private CompletableFuture<Sample> pending;

    public TelemetrySampler(Supplier<String> read, IntSupplier rate) {
        this(read, rate, System::nanoTime);
    }

    TelemetrySampler(Supplier<String> read, IntSupplier rate, LongSupplier clock) {
        this.read = read;
        this.rate = rate;
        this.clock = clock;
    }

    public synchronized CompletableFuture<Sample> next(long lastSeen) {
        if (worker.isShutdown()) return CompletableFuture.failedFuture(new CancellationException());
        if (pending != null) return pending;
        long remaining = latest == null ? 0 : 1_000_000_000L / rate.getAsInt() - (clock.getAsLong() - sampledAt);
        if (remaining > 0 && latest.sequence() != lastSeen) return CompletableFuture.completedFuture(latest);
        var future = new CompletableFuture<Sample>();
        pending = future;
        worker.schedule(() -> sample(future), Math.max(0, remaining), TimeUnit.NANOSECONDS);
        return future;
    }

    private void sample(CompletableFuture<Sample> future) {
        try {
            long start = clock.getAsLong();
            String json = read.get();
            Sample result;
            synchronized (this) {
                sampledAt = start;
                result = latest = new Sample(latest == null ? 1 : latest.sequence() + 1, json);
                pending = null;
            }
            future.complete(result);
        } catch (RuntimeException failure) {
            synchronized (this) { pending = null; }
            future.completeExceptionally(failure);
        }
    }

    @Override public synchronized void close() {
        worker.shutdownNow();
        if (pending != null) pending.cancel(false);
    }
}
