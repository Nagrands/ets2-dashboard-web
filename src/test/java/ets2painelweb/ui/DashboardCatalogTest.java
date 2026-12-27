package ets2painelweb.ui;

import ets2painelweb.Language;
import ets2painelweb.config.PersistedSettings;
import ets2painelweb.catalog.PanelCatalog;
import java.nio.file.Files;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.*;
import java.awt.*;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class DashboardCatalogTest {
    @Test void linksAndButtonsFollowTheSelectedAdapter(@TempDir Path home) throws Exception {
        var panels = PanelCatalog.read(Path.of("html"));
        assertTrue(panels.stream().anyMatch(panel -> panel.id().equals("premium-digital")));
        assertTrue(panels.stream().noneMatch(panel -> List.of("digital","controls","gauges").contains(panel.id())));
        var loaded = new CountDownLatch(2 * panels.size());
        SwingUtilities.invokeAndWait(() -> {
            String original = Language.tr("ru", "en");
            try {
                for (String lang : List.of("ru", "en")) {
                    Language.select(lang);
                    List<String> opened = new ArrayList<>();
                    List<String> copied = new ArrayList<>();
                    DashboardCatalog catalog = new DashboardCatalog(Path.of("html"), PersistedSettings.load(home.resolve("settings.json")), opened::add, copied::add);
                    components(catalog.page, JLabel.class).forEach(label ->
                        label.addPropertyChangeListener("icon", event -> {
                            assertTrue(SwingUtilities.isEventDispatchThread());
                            if (event.getNewValue() != null) loaded.countDown();
                        }));
                    List<JButton> buttons = components(catalog.page, JButton.class)
                            .filter(b -> b.getText() != null && !b.getText().isBlank() && b.getIcon() != DashboardIcon.STAR).toList();
                    assertEquals(3 * panels.size(), buttons.size());
                    for (String ip : List.of("192.168.1.10", "127.0.0.1", "10.0.0.2")) {
                        String base = "http://" + ip + ":25560/";
                        catalog.updateAddress(new Ipv4NetworkInterface(ip, "LAN", ip), base);
                        opened.clear();
                        copied.clear();
                        for (JButton button : buttons) {
                            if (button.getText().equals(Language.tr("QR-код", "QR code"))) {
                                assertEquals(!ip.equals("127.0.0.1"), button.isEnabled());
                            } else {
                                button.doClick(0);
                            }
                        }
                        List<String> expected = PanelCatalog.read(Path.of("html")).stream().map(p -> p.id())
                                .map(id -> base + "dashboard-host.html?skin=" + id).toList();
                        assertEquals(expected.stream().sorted().toList(), opened.stream().sorted().toList());
                        assertEquals(opened, copied);
                    }
                }
            } finally {
                Language.select(original);
            }
        });
        assertTrue(loaded.await(8, TimeUnit.SECONDS));
    }

    @Test void groupsSurviveRestartAndUseLocalizedDescriptions(@TempDir Path home) throws Exception {
        var file = home.resolve("settings.json");
        var panels = PanelCatalog.read(Path.of("html"));
        for (var panel : panels) {
            for (String lang : List.of("ru", "en")) {
                assertFalse(panel.description(lang).isBlank());
                assertNotEquals(panel.credit(lang), panel.description(lang));
            }
        }
        SwingUtilities.invokeAndWait(() -> {
            for (boolean first : List.of(true, false)) {
                var catalog = new DashboardCatalog(Path.of("html"), PersistedSettings.load(file), url -> {}, url -> {});
                var volvo = components(catalog.page, JToggleButton.class)
                        .filter(b -> b.getText().contains("Volvo")).findFirst().orElseThrow();
                assertEquals(first, volvo.isSelected());
                assertTrue(volvo.getText().endsWith("2"));
                volvo.doClick(0);
                assertEquals(!first, volvo.isSelected());
                catalog.dispose();
            }
        });
        assertTrue(PersistedSettings.load(file).collapsedGroups.isEmpty());
    }

    @Test void reusesThumbnailsUntilImageChanges(@TempDir Path home) throws Exception {
        var cache = new PreviewCache();
        var image = home.resolve("dashboard.jpg");
        Files.copy(Path.of("html/skins/digital/dashboard.jpg"), image);
        var first = cache.read(image);
        assertNotNull(first);
        assertSame(first, cache.read(home.resolve("dashboard.en.jpg")));
        Files.copy(Path.of("html/skins/gauges/dashboard.jpg"), image, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        assertNotSame(first, cache.read(image));
        Files.delete(image);
        assertNull(cache.read(image));
    }

    @Test void missingPreviewsLeaveLinksAvailable(@TempDir Path empty) throws Exception {
        Files.writeString(Files.createDirectories(empty.resolve("skins/my-truck")).resolve("config.json"),
                "{\"config\":{\"name\":\"my-truck\",\"title\":\"Test\"}}");
        Files.writeString(Files.createDirectories(empty.resolve("skins/bad")).resolve("config.json"), "{");
        assertEquals("custom", PanelCatalog.read(empty).getFirst().category());
        var missing = new CountDownLatch(1);
        var file = empty.resolve("settings.json");
        SwingUtilities.invokeAndWait(() -> {
            DashboardCatalog catalog = new DashboardCatalog(empty, PersistedSettings.load(file), url -> {}, url -> {});
            components(catalog.page, JButton.class).filter(b -> b.getIcon() == DashboardIcon.STAR).findFirst().orElseThrow().doClick(0);
            assertTrue(PersistedSettings.load(file).favorites.contains("my-truck"));
            catalog.updateAddress(new Ipv4NetworkInterface("lan", "LAN", "10.0.0.1"), "http://10.0.0.1:8080/");
            components(catalog.page, JLabel.class).forEach(label ->
                label.addPropertyChangeListener("text", event -> {
                    if (Language.tr("Нет превью", "No preview").equals(event.getNewValue())) missing.countDown();
                }));
            assertEquals(1, components(catalog.page, JTextArea.class).filter(a -> !a.getText().isEmpty()).count());
        });
        assertTrue(missing.await(5, TimeUnit.SECONDS));
    }

    @Test void catalogFitsNarrowViewports(@TempDir Path home) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            String original = Language.tr("ru", "en");
            var previous = UIManager.getLookAndFeel();
            try {
                assertTrue(ThemeManager.apply("dark"));
                for (String lang : List.of("ru", "en")) {
                    Language.select(lang);
                    var catalog = new DashboardCatalog(Path.of("html"), PersistedSettings.load(home.resolve("settings.json")),
                            url -> {}, url -> {});
                    catalog.updateAddress(new Ipv4NetworkInterface("lan", "LAN", "192.168.100.100"),
                            "http://192.168.100.100:25555/");
                    var scroll = catalog.scrollPane();
                    for (int width : new int[]{940, 570, 420, 940}) {
                        scroll.setSize(width, 420);
                        scroll.doLayout();
                        catalog.reflow(scroll.getViewport().getWidth());
                        layoutTree(scroll);
                        assertFalse(scroll.getHorizontalScrollBar().isVisible());
                        assertTrue(scroll.getVerticalScrollBar().isVisible());
                        checkBounds(catalog.page);
                    }
                    catalog.dispose();
                }
            } finally {
                Language.select(original);
                try { UIManager.setLookAndFeel(previous); }
                catch (UnsupportedLookAndFeelException e) { throw new AssertionError(e); }
            }
        });
    }

    private static void layoutTree(Container root) {
        root.doLayout();
        for (var c : root.getComponents()) if (c instanceof Container child) layoutTree(child);
    }

    private static void checkBounds(Container root) {
        for (var c : root.getComponents()) {
            if (!c.isVisible()) continue;
            if (c instanceof AbstractButton || c instanceof JTextArea) {
                assertTrue(c.getWidth() > 0 && c.getHeight() >= c.getPreferredSize().height,
                        () -> c + " preferred " + c.getPreferredSize());
                assertTrue(new Rectangle(root.getSize()).contains(c.getBounds()), () -> c + " in " + root.getSize());
            }
            if (c instanceof Container child) checkBounds(child);
        }
    }

    private static <T> Stream<T> components(Container parent, Class<T> type) {
        return Arrays.stream(parent.getComponents()).flatMap(child -> {
            if (type.isInstance(child)) return Stream.of(type.cast(child));
            return child instanceof Container nested ? components(nested, type) : Stream.empty();
        });
    }
}
