package ets2painelweb.ui;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import static ets2painelweb.Language.tr;

/** Session history owned by the Swing event thread. Messages follow the desktop language. */
final class EventLog {
    static final int LIMIT = 300;
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss");

    enum Level {
        INFO, SUCCESS, WARNING, ERROR;

        @Override public String toString() {
            return switch (this) {
                case INFO -> tr("Сведения", "Info");
                case SUCCESS -> tr("Успех", "Success");
                case WARNING -> tr("Внимание", "Warning");
                case ERROR -> tr("Ошибка", "Error");
            };
        }
    }

    record Entry(String time, Level level, Supplier<String> message) {
        @Override public String toString() {
            return time + "  [" + level + "]  " + message.get().replace('\n', ' ').replace('\r', ' ');
        }
    }

    private final Deque<Entry> entries = new ArrayDeque<>();
    private final Runnable changed;

    EventLog(Runnable changed) { this.changed = changed; }

    void add(Level level, Supplier<String> message) {
        add(new Entry(LocalTime.now().format(CLOCK), level, message));
    }

    void add(Entry entry) {
        entries.addFirst(entry);
        if (entries.size() > LIMIT) entries.removeLast();
        changed.run();
    }

    void clear() {
        entries.clear();
        changed.run();
    }

    int size() { return entries.size(); }

    String recent() {
        return entries.stream().limit(3).map(Entry::toString).collect(Collectors.joining("\n"));
    }

    List<Entry> matching(Level filter, String query) {
        String text = query.strip().toLowerCase(Locale.ROOT);
        return entries.stream().filter(e -> filter == null || e.level == filter)
                .filter(e -> text.isEmpty() || e.toString().toLowerCase(Locale.ROOT).contains(text)).toList();
    }
}
