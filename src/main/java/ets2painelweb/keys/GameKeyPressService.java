package ets2painelweb.keys;

import static ets2painelweb.Language.tr;

import ets2painelweb.config.AppConfig;
import ets2painelweb.telemetry.RunningGameDetector;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

public final class GameKeyPressService {

    private static final Logger LOG = LoggerFactory.getLogger(GameKeyPressService.class);
    private static final Set<String> GAME_PROCESS_NAMES =
            Set.of(RunningGameDetector.ETS2_PROCESS, RunningGameDetector.ATS_PROCESS);
    private static final DateTimeFormatter HHMMSS = DateTimeFormatter.ofPattern("HH:mm:ss");

    public enum Result {
        OK(200, "OK", "OK"),
        FORBIDDEN(403, "Вне локальной сети", "Outside local network"),
        UNKNOWN_ACTION(404, "Неизвестная команда", "Unknown action"),
        GAME_NOT_FOCUSED(409, "Игра не в фокусе", "Game not in focus");

        public final int httpStatus;
        private final String ru, en;

        Result(int httpStatus, String ru, String en) {
            this.httpStatus = httpStatus;
            this.ru = ru;
            this.en = en;
        }

        public String message() {
            return tr(ru, en);
        }
    }

    public record KeyEvent(String time, String ip, String actionName, String keyName, Result result) {
        public String action() { return keyName == null ? actionName : actionName + " [" + keyName + "]"; }


        public String message() {
            String outcome = switch (result) {
                case OK -> "ok";
                case FORBIDDEN -> tr("Отклонено (вне локальной сети)", "Denied (outside local network)");
                case GAME_NOT_FOCUSED -> tr("Пропущено (игра не в фокусе)", "Ignored (game not in focus)");
                case UNKNOWN_ACTION -> result.message();
            };
            return ip + "  " + action() + "  " + outcome;
        }

        public String line() { return time + "  " + message(); }
    }

    private volatile KeyActionWhitelist whitelist;
    private final KeySender sender;
    private final boolean onlyLocalNetwork;
    private final boolean sendToAnyWindow;
    private final int holdMs;
    private final int pauseAfterReleaseMs;
    private final List<Consumer<KeyEvent>> keyPressLogListeners = new CopyOnWriteArrayList<>();

    public GameKeyPressService(KeyActionWhitelist whitelist, KeySender sender, boolean onlyLocalNetwork,
                               boolean sendToAnyWindow, int holdMs, int pauseAfterReleaseMs) {
        this.whitelist = whitelist;
        this.sender = sender;
        this.onlyLocalNetwork = onlyLocalNetwork;
        this.sendToAnyWindow = sendToAnyWindow;
        this.holdMs = holdMs;
        this.pauseAfterReleaseMs = pauseAfterReleaseMs;
    }

    public GameKeyPressService(KeyActionWhitelist whitelist, KeySender sender, AppConfig config) {
        this(whitelist, sender, config.keysLanOnly(), config.keysAnyWindow(), config.keyPressMs(), config.keyReleaseMs());
    }

    public void addKeyPressLogListener(Consumer<String> listener) {
        addKeyEventListener(event -> listener.accept(event.line()));
    }

    public void addKeyEventListener(Consumer<KeyEvent> listener) {
        keyPressLogListeners.add(listener);
    }

    public boolean isFromAllowedNetwork(String remoteIp) {
        return !onlyLocalNetwork || LocalNetworkAddresses.isLocalNetwork(remoteIp);
    }

    public boolean isGameWindowInForeground() {
        String processName = sender.foregroundProcessNameLowercaseWithoutExe();
        return processName != null && GAME_PROCESS_NAMES.contains(processName);
    }

    public boolean sendsToAnyWindow() {
        return sendToAnyWindow;
    }

    public KeyActionWhitelist whitelist() {
        return whitelist;
    }

    public synchronized void saveBindings(Path file, KeyActionWhitelist updated) throws IOException {
        updated.write(file);
        whitelist = updated;
    }

    public Result pressIfAllowed(String actionName, String remoteIp) {
        if (!isFromAllowedNetwork(remoteIp)) {
            logKeyPress(remoteIp, actionName, Result.FORBIDDEN);
            return Result.FORBIDDEN;
        }
        return sendWhenReady(actionName, remoteIp);
    }

    // Serialize the final binding lookup and focus check with the actual key press.
    private synchronized Result sendWhenReady(String actionName, String remoteIp) {
        var action = whitelist.find(actionName);
        if (action.isEmpty()) {
            logKeyPress(remoteIp, actionName, Result.UNKNOWN_ACTION);
            return Result.UNKNOWN_ACTION;
        }
        if (!sendToAnyWindow && !isGameWindowInForeground()) {
            logKeyPress(remoteIp, action.get().name(), Result.GAME_NOT_FOCUSED);
            return Result.GAME_NOT_FOCUSED;
        }
        sender.pressAndRelease(action.get().scancode(), holdMs, pauseAfterReleaseMs);
        logKeyPress(remoteIp, action.get().name(), action.get().key(), Result.OK);
        return Result.OK;
    }

    private void logKeyPress(String ip, String action, Result result) {
        logKeyPress(ip, action, null, result);
    }

    private void logKeyPress(String ip, String action, String key, Result result) {
        if (key != null) key = key.replace('\r', ' ').replace('\n', ' ');
        String name = String.valueOf(action).replace('\r', ' ').replace('\n', ' ');
        KeyEvent event = new KeyEvent(LocalTime.now().format(HHMMSS), ip, name, key, result);
        LOG.info(tr("Клавиша: {}", "Key: {}"), event.line());
        for (Consumer<KeyEvent> listener : keyPressLogListeners) {
            try {
                listener.accept(event);
            } catch (RuntimeException ignored) {
            }
        }
    }
}
