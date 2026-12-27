package ets2painelweb.ui;

import ets2painelweb.Language;
import ets2painelweb.keys.GameKeyPressService;
import ets2painelweb.keys.KeyActionWhitelist;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.*;
import java.awt.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class KeyEditorTest {
    @Test void draggingMovesOnlyTheDraft(@TempDir Path directory) throws Exception {
        var defaults = KeyActionWhitelist.defaults();
        var service = new GameKeyPressService(defaults, null, true, false, 0, 0);
        Path file = directory.resolve("keys.json");
        var editor = new KeyEditor(service, file);
        SwingUtilities.invokeAndWait(() -> {
            JPanel page = editor.build();
            page.setSize(1000, page.getPreferredSize().height);
            layout(page);
            var up = descendants(page).filter(c -> c instanceof JButton b && b.getIcon() == DashboardIcon.UP)
                    .findFirst().orElseThrow();
            assertEquals(30, up.getHeight());
            assertTrue(up.getParent().getY() >= 6);
            var handles = descendants(page).filter(c -> c.getCursor().getType() == Cursor.MOVE_CURSOR).toList();
            assertTrue(handles.size() >= 3);
            var first = (JLabel) handles.getFirst();
            var point = SwingUtilities.convertPoint(handles.get(2), 3, 5, first);
            for (int id : new int[]{java.awt.event.MouseEvent.MOUSE_DRAGGED, java.awt.event.MouseEvent.MOUSE_RELEASED}) {
                first.dispatchEvent(new java.awt.event.MouseEvent(first, id, 0,
                        java.awt.event.InputEvent.BUTTON1_DOWN_MASK, point.x, point.y, 1, false));
            }
            var moved = descendants(page).filter(c -> c.getCursor().getType() == Cursor.MOVE_CURSOR).toList();
            assertEquals(first.getText(), ((JLabel)moved.get(2)).getText());
            assertEquals(((JLabel)handles.get(1)).getText(), ((JLabel)moved.getFirst()).getText());
            assertSame(defaults, service.whitelist());
            assertFalse(Files.exists(file));
        });
    }

    private static void layout(Container root) {
        root.doLayout();
        for (var c : root.getComponents()) if (c instanceof Container child) layout(child);
    }

    @Test void resetStaysInDraftAcrossLanguageChangesUntilSaved(@TempDir Path directory) throws Exception {
        Path path = directory.resolve("keys.json");
        var custom = KeyActionWhitelist.defaults().withKey("hazard", 0x23, "H");
        var service = new GameKeyPressService(custom, null, true, false, 0, 0);
        String language = Language.tr("ru", "en");
        var editor = new KeyEditor(service, path, () -> true);
        var finished = new CountDownLatch(1);
        var uiResponded = new CountDownLatch(1);
        var current = new AtomicReference<JPanel>();
        try {
            // Hold the same lock as a running game command while requesting Save.
            synchronized (service) {
                SwingUtilities.invokeAndWait(() -> {
                    Language.select("ru");
                    JPanel ru = editor.build();
                    assertFalse(button(ru, "Сохранить").isEnabled());
                    button(ru, "Сброс").doClick(0);
                    assertSame(custom, service.whitelist());
                    assertFalse(Files.exists(path));
                    Language.select("en");
                    JPanel en = editor.build();
                    assertTrue(button(en, "Save").isEnabled());
                    current.set(en);
                });
                SwingUtilities.invokeLater(() -> {
                    button(current.get(), "Save").doClick(0);
                    uiResponded.countDown();
                });
                assertTrue(uiResponded.await(2, TimeUnit.SECONDS), "Save blocked Swing");
                SwingUtilities.invokeAndWait(() -> {
                    assertFalse(button(current.get(), "Save").isEnabled());
                    assertFalse(editor.canClose());
                    // Rebuilding the window while the write is pending keeps the controls locked.
                    current.set(editor.build());
                    var reset = button(current.get(), "Reset");
                    assertFalse(reset.isEnabled());
                    reset.addPropertyChangeListener("enabled", e -> finished.countDown());
                });
            }
            assertTrue(finished.await(5, TimeUnit.SECONDS));
            SwingUtilities.invokeAndWait(() -> {
                assertTrue(editor.canClose());
                assertFalse(button(current.get(), "Save").isEnabled());
            });
        } finally {
            SwingUtilities.invokeAndWait(() -> Language.select(language));
        }
        assertEquals(0x21, service.whitelist().find("hazard").orElseThrow().scancode());
        assertEquals(service.whitelist().all(), KeyActionWhitelist.read(path).all());
    }

    private static java.util.stream.Stream<java.awt.Component> descendants(Container parent) {
        return Arrays.stream(parent.getComponents()).flatMap(c -> c instanceof JPanel p
                ? descendants(p) : java.util.stream.Stream.of(c));
    }

    private static JButton button(JPanel panel, String text) {
        return descendants(panel).flatMap(c -> c instanceof JButton b && b.getComponentPopupMenu() != null
                ? java.util.stream.Stream.concat(java.util.stream.Stream.of(c), descendants(b.getComponentPopupMenu()))
                : java.util.stream.Stream.of(c))
                .filter(JButton.class::isInstance).map(JButton.class::cast)
                .filter(b -> text.equals(b.getText())).findFirst().orElseThrow();
    }
}
