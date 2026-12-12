package ets2painelweb.telemetry;

import static ets2painelweb.Language.tr;

import com.fasterxml.jackson.databind.ObjectMapper;
import ets2painelweb.config.AppConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class TelemetryJsonSource implements AutoCloseable {

    private static final Logger LOG = LoggerFactory.getLogger(TelemetryJsonSource.class);
    private static final ObjectMapper JSON = new ObjectMapper();

    public enum Status { TEST_FILE, CONNECTED, GAME_RUNNING, GAME_NOT_RUNNING }

    private final AppConfig config;
    private final TelemetryStructLayout layout;
    private final GameSharedMemoryReader memory;

    public TelemetryJsonSource(AppConfig config) {
        this.config = config;
        this.layout = TelemetryStructLayout.get();
        this.memory = new GameSharedMemoryReader(GameSharedMemoryReader.MAP_NAME, layout.totalBytes());
    }

    public synchronized String currentJson() {
        if (config.useTestTelemetry()) {
            try {
                return Files.readString(config.testTelemetryFile(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                LOG.error(tr("Не удалось прочитать {}", "Could not read {}"), config.testTelemetryFile(), e);
            }
        }
        try {
            return JSON.writeValueAsString(TelemetryJsonMapper.toJson(readSnapshot(), gameState()));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    public synchronized TelemetrySnapshot readSnapshot() {
        if (!RunningGameDetector.isGameRunning()) {
            releaseStaleMappingSoItReopensWhenGameStarts();
            return TelemetrySnapshot.allZerosForDisconnectedGame(layout);
        }
        byte[] data = memory.copyWholeStructOrNull();
        return data == null ? TelemetrySnapshot.allZerosForDisconnectedGame(layout) : new TelemetrySnapshot(layout, data);
    }

    private void releaseStaleMappingSoItReopensWhenGameStarts() {
        memory.close();
    }

    protected TelemetryJsonMapper.GameProcessState gameState() {
        return new TelemetryJsonMapper.GameProcessState(RunningGameDetector.isGameRunning(),
                RunningGameDetector.lastSeenGameShortNameOrNull());
    }

    public synchronized Status status() {
        if (config.useTestTelemetry()) return Status.TEST_FILE;
        if (!RunningGameDetector.isGameRunning()) return Status.GAME_NOT_RUNNING;
        return memory.isConnected() ? Status.CONNECTED : Status.GAME_RUNNING;
    }

    @Override
    public synchronized void close() {
        memory.close();
    }
}
