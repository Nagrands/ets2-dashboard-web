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
import java.util.Map;
import java.util.HashMap;
import java.util.LinkedHashMap;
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
        CONFLICT(409,"Конфликт клавиш","Key conflict"),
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
                case CONFLICT -> result.message();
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

    private record Active(KeyActionWhitelist.Action action, String owner, long until) {}
    private final Map<String,Active> active = new LinkedHashMap<>();
    private final Map<String,Long> panels = new HashMap<>();
    private String targetProcess;
    private long revision = System.currentTimeMillis();
    private final Map<Integer,Long> cooldown = new HashMap<>();

    private static boolean modifier(int scan) {
        return scan == 29 || scan == 42 || scan == 54 || scan == 56;
    }

    private boolean conflicts(KeyActionWhitelist.Action a) {
        for (var held : active.values()) {
            var other = held.action();
            if (modifier(other.scancode()) || modifier(a.scancode()) || other.modifiers() != a.modifiers() || other.codes().contains(a.scancode())
                    || a.codes().contains(other.scancode())) return true;
        }
        return false;
    }

    private void release(String id) {
        var held = active.remove(id);
        if (held == null) return;
        if (held.action().mode()==KeyActionWhitelist.Mode.PRESS)
            cooldown.put(held.action().scancode(),System.nanoTime()+pauseAfterReleaseMs*1000000L);
        for (int code : held.action().codes().reversed()) {
            if (active.values().stream().noneMatch(h -> h.action().codes().contains(code)))
                sender.change(code,false);
        }
    }

    public synchronized void clearPanels() {
        panels.clear();
        List.copyOf(active.keySet()).forEach(this::release);
    }

    public synchronized void tick() {
        long now = System.nanoTime();
        panels.values().removeIf(t -> now - t > 2_500_000_000L);
        if (active.isEmpty()) return;
        boolean reset = panels.isEmpty() || !java.util.Objects.equals(targetProcess,
                sender.foregroundProcessNameLowercaseWithoutExe());
        for (String id : List.copyOf(active.keySet())) {
            var h = active.get(id);
            if (reset || now >= h.until() || (!panels.containsKey(h.owner())
                    && h.action().mode() != KeyActionWhitelist.Mode.TOGGLE)) release(id);
        }
    }

    public synchronized Map<String,Object> panel(String client, String op, String id, long version, String ip) {
        var reply = new java.util.HashMap<String,Object>();
        if (!isFromAllowedNetwork(ip)) return Map.of("error","network");
        if (op.equals("leave")) panels.remove(client);
        else if (op.equals("sync")) panels.put(client,System.nanoTime());
        tick();
        var a = whitelist.find(id).orElse(null);
        var held = active.get(id);
        if (op.equals("up") && held != null && held.owner().equals(client)
                && held.action().mode() == KeyActionWhitelist.Mode.HOLD) release(id);
        if (op.equals("down")) {
            String foreground = sender.foregroundProcessNameLowercaseWithoutExe();
            if (version != revision || a == null || !a.visible() || !panels.containsKey(client))
                reply.put("error","refresh");
            else if (held != null && (a.mode() == KeyActionWhitelist.Mode.TOGGLE || a.mode() == KeyActionWhitelist.Mode.TIMER))
                release(id);
            else if ((!sendToAnyWindow && (foreground==null || !GAME_PROCESS_NAMES.contains(foreground)))
                    || (!active.isEmpty() && !java.util.Objects.equals(targetProcess,foreground))) reply.put("error","focus");
            else if (conflicts(a) || System.nanoTime() < cooldown.getOrDefault(a.scancode(),Long.MIN_VALUE))
                reply.put("error","busy");
            else {
                targetProcess = foreground;
                long duration = switch (a.mode()) {
                    case PRESS -> Math.max(1,holdMs);
                    case TIMER -> a.duration();
                    default -> 0;
                };
                for (int code : a.codes()) {
                    if (active.values().stream().noneMatch(h -> h.action().codes().contains(code)))
                        sender.change(code,true);
                }
                active.put(id,new Active(a,client,duration == 0 ? Long.MAX_VALUE : System.nanoTime()+duration*1000000L));
                logKeyPress(ip,id,a.binding(),Result.OK);
            }
        }
        reply.put("revision",revision);
        if (version != revision) reply.put("actions",whitelist.all().values().stream()
                .filter(KeyActionWhitelist.Action::visible).toList());
        var states = new java.util.HashMap<String,Long>();
        active.forEach((key,h) -> states.put(key,h.until()==Long.MAX_VALUE ? -1L :
                Math.max(0,(h.until()-System.nanoTime())/1000000L)));
        reply.put("active",states);
        return reply;
    }

    private final Object saveLock = new Object();

    public void saveBindings(Path file, KeyActionWhitelist updated) throws IOException {
        // Disk I/O must not delay timer expiry or focus checks.
        synchronized (saveLock) {
            updated.write(file);
            publish(updated);
        }
    }

    private synchronized void publish(KeyActionWhitelist updated) {
        for (String id : List.copyOf(active.keySet()))
            if (!active.get(id).action().equals(updated.all().get(id))) release(id);
        whitelist = updated;
        revision++;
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
        var a = action.get();
        if (conflicts(a)) return Result.CONFLICT;
        if (a.modifiers() == 0) sender.pressAndRelease(a.scancode(), holdMs, pauseAfterReleaseMs);
        else {
            for (int code : a.codes())
                if (active.values().stream().noneMatch(h -> h.action().codes().contains(code))) sender.change(code,true);
            active.put(a.name(),new Active(a,"",0));
            try { Thread.sleep(holdMs); } catch (InterruptedException ex) { Thread.currentThread().interrupt(); }
            finally { release(a.name()); }
        }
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
