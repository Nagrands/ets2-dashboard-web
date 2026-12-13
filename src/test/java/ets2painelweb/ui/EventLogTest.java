package ets2painelweb.ui;

import ets2painelweb.Language;
import org.junit.jupiter.api.Test;

import javax.swing.*;
import java.awt.*;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import static ets2painelweb.ui.EventLog.Level.*;
import static org.junit.jupiter.api.Assertions.*;

class EventLogTest {
    @Test void boundsSessionAndKeepsRecentEventsIndependentOfFilters() {
        var log = new EventLog(() -> {});
        for (int i = 0; i <= 300; i++) {
            String id = "event-" + i;
            log.add(INFO, () -> id);
        }
        assertEquals(300, log.size());
        assertTrue(log.matching(null, "event-0").isEmpty());
        assertEquals(3, log.recent().lines().count());
        assertTrue(log.recent().lines().findFirst().orElseThrow().endsWith("event-300"));
        log.add(WARNING, () -> "Аварийка [F]\r\n192.168.1.1");
        assertEquals(1, log.matching(WARNING, "  АВАРИЙКА [f] ").size());
        assertTrue(log.matching(SUCCESS, "192.168.1.1").isEmpty());
        assertEquals(3, log.recent().lines().count());
        log.clear();
        assertEquals("", log.recent());
        assertEquals(0, log.size());
    }

    @Test void filtersAndCopyFollowLanguageAndRebuilds() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            String original = Language.tr("ru", "en");
            try {
                Language.select("ru");
                var reference = new AtomicReference<LogPanel>();
                var log = new EventLog(() -> reference.get().refresh());
                var view = new LogPanel(log);
                reference.set(view);
                var copied = new AtomicReference<String>();
                var page = view.build(copied::set, () -> {});
                assertFalse(button(page, "Копировать").isEnabled());
                log.add(SUCCESS, () -> "hazard [F]");
                log.add(WARNING, () -> Language.tr("Пропущено hazard", "Ignored hazard"));
                log.add(WARNING, () -> "engine");
                components(page, JTextField.class).findFirst().orElseThrow().setText("HAZARD");
                components(page, JComboBox.class).findFirst().orElseThrow().setSelectedItem(WARNING);
                button(page, "Копировать").doClick(0);
                assertTrue(copied.get().endsWith("Пропущено hazard"));
                assertEquals(1, copied.get().lines().count());
                Language.select("en");
                page = view.build(copied::set, () -> {});
                button(page, "Copy").doClick(0);
                assertTrue(copied.get().endsWith("[Warning]  Ignored hazard"));
                assertEquals(1, copied.get().lines().count());
                log.add(WARNING, () -> "hazard 2");
                button(page, "Copy").doClick(0);
                assertEquals(2, copied.get().lines().count());
                components(page, JTextField.class).findFirst().orElseThrow().setText("not found");
                assertFalse(button(page, "Export…").isEnabled());
                assertTrue(button(page, "Clear all…").isEnabled());
                log.clear();
                assertFalse(button(page, "Clear all…").isEnabled());
            } finally {
                Language.select(original);
            }
        });
    }

    private static JButton button(Container page, String title) {
        return components(page, JButton.class).filter(b -> title.equals(b.getText())).findFirst().orElseThrow();
    }

    private static <T> Stream<T> components(Container parent, Class<T> type) {
        return Arrays.stream(parent.getComponents()).flatMap(child -> {
            if (type.isInstance(child)) return Stream.of(type.cast(child));
            return child instanceof Container nested ? components(nested, type) : Stream.empty();
        });
    }
}
