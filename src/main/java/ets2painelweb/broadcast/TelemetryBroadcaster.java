package ets2painelweb.broadcast;

import static ets2painelweb.Language.tr;

import ets2painelweb.config.AppConfig;
import ets2painelweb.telemetry.TelemetryJsonSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public final class TelemetryBroadcaster implements AutoCloseable {

    private static final Logger LOG = LoggerFactory.getLogger(TelemetryBroadcaster.class);

    private final AppConfig config;
    private final TelemetryJsonSource telemetry;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private ScheduledExecutorService timer;

    public TelemetryBroadcaster(AppConfig config, TelemetryJsonSource telemetry) {
        this.config = config;
        this.telemetry = telemetry;
    }

    public boolean isEnabled() {
        return !config.broadcastUrl().isEmpty();
    }

    public void start() {
        if (!isEnabled()) return;
        timer = Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, "broadcast");
            thread.setDaemon(true);
            return thread;
        });
        timer.scheduleWithFixedDelay(this::postTelemetryWithCredentialHeaders, config.broadcastRateSeconds(),
                config.broadcastRateSeconds(), TimeUnit.SECONDS);
        LOG.info(tr("Передача в {} каждые {} с", "Broadcasting to {} every {} s"), config.broadcastUrl(), config.broadcastRateSeconds());
    }

    private void postTelemetryWithCredentialHeaders() {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(config.broadcastUrl()))
                    .timeout(Duration.ofSeconds(15))
                    .header("Content-Type", "application/json; charset=utf-8")
                    .header("X-UserId", base64(config.broadcastUserId()))
                    .header("X-UserPassword", base64(config.broadcastUserPassword()))
                    .POST(HttpRequest.BodyPublishers.ofString(telemetry.currentJson(), StandardCharsets.UTF_8))
                    .build();
            http.send(request, HttpResponse.BodyHandlers.discarding());
        } catch (Exception e) {
            LOG.error(tr("Ошибка передачи: {}", "Broadcast failed: {}"), e.toString());
        }
    }

    private static String base64(String text) {
        return Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public void close() {
        if (timer != null) timer.shutdownNow();
        http.shutdownNow();
    }
}
