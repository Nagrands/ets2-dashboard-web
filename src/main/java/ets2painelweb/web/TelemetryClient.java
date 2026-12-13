package ets2painelweb.web;

import ets2painelweb.telemetry.TelemetrySampler;
import org.eclipse.jetty.websocket.api.WriteCallback;

import java.util.function.BiConsumer;

/** One in-flight response per socket. Coalesce extra requests, never queue old frames. */
final class TelemetryClient implements WriteCallback {
    private final TelemetrySampler sampler;
    private final BiConsumer<String, WriteCallback> send;
    private final Runnable close;
    private long sequence;
    private boolean busy;
    private boolean requested;
    private boolean disconnected;

    TelemetryClient(TelemetrySampler sampler, BiConsumer<String, WriteCallback> send, Runnable close) {
        this.sampler = sampler;
        this.send = send;
        this.close = close;
    }

    synchronized void request() {
        if (disconnected) return;
        if (busy) {
            requested = true;
            return;
        }
        busy = true;
        // Even entering the socket implementation must not block the shared sampler.
        sampler.next(sequence).whenCompleteAsync((sample, failure) -> {
            if (failure != null) {
                writeFailed(failure);
                return;
            }
            synchronized (this) {
                if (disconnected) return;
                sequence = sample.sequence();
            }
            try {
                send.accept(sample.json(), this);
            } catch (RuntimeException e) {
                writeFailed(e);
            }
        }, Thread::startVirtualThread);
    }

    @Override public synchronized void writeSuccess() {
        busy = false;
        if (requested) {
            requested = false;
            request();
        }
    }

    @Override public void writeFailed(Throwable failure) {
        synchronized (this) {
            if (disconnected) return;
            disconnect();
        }
        close.run();
    }

    synchronized void disconnect() {
        disconnected = true;
        requested = false;
    }
}
