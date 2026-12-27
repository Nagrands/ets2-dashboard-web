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
                assertFalse(button(page, "Копировать все").isEnabled());
                log.add(SUCCESS, () -> "hazard [F]");
                log.add(WARNING, () -> Language.tr("Пропущено hazard", "Ignored hazard"));
                log.add(WARNING, () -> "engine");
                components(page, JTextField.class).findFirst().orElseThrow().setText("HAZARD");
                components(page, JToggleButton.class).filter(b -> b.getText().contains("Внимание  1")).findFirst().orElseThrow().doClick(0);
                button(page, "Копировать видимые").doClick(0);
                assertTrue(copied.get().endsWith("Пропущено hazard"));
                assertEquals(1, copied.get().lines().count());
                Language.select("en");
                page = view.build(copied::set, () -> {});
                button(page, "Copy visible").doClick(0);
                assertTrue(copied.get().endsWith("[Warning]  Ignored hazard"));
                assertEquals(1, copied.get().lines().count());
                log.add(WARNING, () -> "hazard 2");
                button(page, "Copy visible").doClick(0);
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

    @Test void visibleSelectionAndExportFollowTheDisplayedOrder(@org.junit.jupiter.api.io.TempDir java.nio.file.Path dir)
            throws Exception {
        var file = dir.resolve("events.txt");
        SwingUtilities.invokeAndWait(() -> {
            var reference = new AtomicReference<LogPanel>();
            var log = new EventLog(() -> reference.get().refresh());
            var view = new LogPanel(log);
            reference.set(view);
            var copied = new AtomicReference<String>();
            var page = view.build(copied::set, () -> {});
            log.add(INFO, () -> "двигатель");
            log.add(ERROR, () -> "плагин 1");
            log.add(ERROR, () -> "плагин 2");
            var table = components(page, LogTable.class).findFirst().orElseThrow();
            var search = components(page, JTextField.class).findFirst().orElseThrow();
            var copy = button(page, Language.tr("Копировать все", "Copy all"));
            table.addRowSelectionInterval(0, 0);
            assertEquals(Language.tr("Копировать выбранные", "Copy selected"), copy.getText());
            table.addRowSelectionInterval(2, 2);
            log.add(SUCCESS, () -> "плагин 3");
            assertArrayEquals(new int[]{1, 3}, table.getSelectedRows());
            search.setText("плагин");
            assertArrayEquals(new int[]{1}, table.getSelectedRows());
            var header = table.getTableHeader();
            header.dispatchEvent(new java.awt.event.MouseEvent(header, java.awt.event.MouseEvent.MOUSE_CLICKED,
                    0, 0, 5, 5, 1, false, java.awt.event.MouseEvent.BUTTON1));
            copy.doClick(0);
            assertTrue(copied.get().endsWith("плагин 2"));
            assertEquals(1, copied.get().lines().count());
            var expected = log.matching(null, "плагин").reversed().stream().map(Object::toString)
                    .collect(java.util.stream.Collectors.joining(System.lineSeparator()));
            assertEquals(expected, view.exportText());
            try {
                LogPanel.writeExport(file, view.exportText());
                assertEquals(expected, java.nio.file.Files.readString(file));
            } catch (java.io.IOException e) {
                fail(e);
            }
            components(page, JToggleButton.class).filter(b -> b.getText().contains(SUCCESS.toString()))
                    .findFirst().orElseThrow().doClick(0);
            assertEquals(0, table.getSelectedRowCount());
            copy.doClick(0);
            assertTrue(copied.get().endsWith("плагин 3"));
            assertEquals(copied.get(), view.exportText());
            view.clearIfConfirmed(message -> {
                assertTrue(message.contains("4") && message.contains("3"));
                return false;
            });
            assertEquals(4, log.size());
            view.clearIfConfirmed(message -> true);
            assertEquals(0, log.size());
            assertEquals("", view.exportText());
        });
    }

    @Test void wrapsPathsAndKeepsDistinctEqualEventsSelected() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var table = new LogTable();
            String path = "C:/" + "каталог".repeat(48);
            java.util.function.Supplier<String> supplier = () -> path;
            var first = new EventLog.Entry("23:59:59", WARNING, supplier, null);
            var second = new EventLog.Entry("23:59:59", WARNING, supplier, null);
            table.updateRows(java.util.List.of(second, first), false, true);
            table.setSize(520, 400);
            table.doLayout();
            int narrow = table.getRowHeight(0);
            assertTrue(narrow > table.getRowHeight());
            table.setSize(1050, 400);
            table.doLayout();
            assertTrue(table.getRowHeight(0) < narrow);
            table.setRowSelectionInterval(0, 0);
            table.updateRows(java.util.List.of(first, second), true, true);
            assertArrayEquals(new int[]{1}, table.getSelectedRows());
            assertSame(second, table.forCopy().getFirst());
            assertTrue(table.forCopy().getFirst().toString().endsWith(path));
        });
    }

    @Test void followsNewestEdgeAndAnchorsHistoryInBothDirections() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            for (boolean ascending : new boolean[]{true, false}) {
                var table = new LogTable();
                var viewport = new JViewport();
                viewport.setSize(620, 150);
                viewport.setView(table);
                var log = new EventLog(() -> {});
                for (int i = 0; i < 30; i++) {
                    String value = "event " + i;
                    log.add(INFO, () -> value);
                }
                Runnable refresh = () -> {
                    var rows = log.matching(null, "");
                    table.updateRows(ascending ? rows.reversed() : rows, ascending, false);
                    viewport.doLayout();
                    table.doLayout();
                };
                refresh.run();
                log.add(ERROR, () -> "new");
                refresh.run();
                assertEquals(ascending ? table.getHeight() - 150 : 0, viewport.getViewPosition().y);
                viewport.setViewPosition(new Point(0, 10 * table.getRowHeight() + 3));
                Object anchor = table.getValueAt(10, 2);
                log.add(WARNING, () -> "next");
                refresh.run();
                assertEquals(anchor, table.getValueAt(table.rowAtPoint(viewport.getViewPosition()), 2));
                assertEquals(3, viewport.getViewPosition().y % table.getRowHeight());
            }
        });
    }

    @Test void largeControlsStayInsideCompactPanel() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var log = new EventLog(() -> {});
            for (int i = 0; i < 300; i++) log.add(INFO, () -> "event");
            var page = new LogPanel(log).build(text -> {}, () -> {});
            page.setSize(675, 450);
            var buttons = components(page, AbstractButton.class)
                    .filter(b -> b.getText() != null && !b.getText().isEmpty()).toList();
            assertEquals(9, buttons.size());
            buttons.forEach(b -> b.setFont(b.getFont().deriveFont(20f)));
            for (int i = 0; i < 3; i++) layout(page);
            for (var b : buttons) {
                assertTrue(b.isVisible());
                assertTrue(new Rectangle(b.getParent().getSize()).contains(b.getBounds()), b.getText());
            }
            assertTrue(components(page, JScrollPane.class).findFirst().orElseThrow().getHeight() > 80);
        });
    }

    private static void layout(Container root) {
        root.doLayout();
        for (var c : root.getComponents()) if (c instanceof Container child) layout(child);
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
