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

import static org.junit.jupiter.api.Assertions.*;

class DashboardCatalogTest {
    @Test void linksAndButtonsFollowTheSelectedAdapter(@TempDir Path home) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            String original = Language.tr("ru", "en");
            try {
                for (String lang : List.of("ru", "en")) {
                    Language.select(lang);
                    List<String> opened = new ArrayList<>();
                    List<String> copied = new ArrayList<>();
                    DashboardCatalog catalog = new DashboardCatalog(Path.of("html"), PersistedSettings.load(home.resolve("settings.json")), opened::add, copied::add);
                    assertEquals(16, components(catalog.page, JLabel.class).filter(l -> l.getIcon() != null).count());
                    List<JButton> buttons = components(catalog.page, JButton.class)
                            .filter(b -> b.getText() != null && !b.getText().isBlank() && !"☆★".contains(b.getText())).toList();
                    assertEquals(48, buttons.size());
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
                        assertEquals(expected, opened);
                        assertEquals(expected, copied);
                    }
                }
            } finally {
                Language.select(original);
            }
        });
    }

    @Test void missingPreviewsLeaveLinksAvailable(@TempDir Path empty) throws Exception {
        Files.writeString(Files.createDirectories(empty.resolve("skins/my-truck")).resolve("config.json"),
                "{\"config\":{\"name\":\"my-truck\",\"title\":\"Test\"}}");
        Files.writeString(Files.createDirectories(empty.resolve("skins/bad")).resolve("config.json"), "{");
        assertEquals("custom", PanelCatalog.read(empty).getFirst().category());
        var file = empty.resolve("settings.json");
        SwingUtilities.invokeAndWait(() -> {
            DashboardCatalog catalog = new DashboardCatalog(empty, PersistedSettings.load(file), url -> {}, url -> {});
            components(catalog.page, JButton.class).filter(b -> "☆".equals(b.getText())).findFirst().orElseThrow().doClick(0);
            assertTrue(PersistedSettings.load(file).favorites.contains("my-truck"));
            catalog.updateAddress(new Ipv4NetworkInterface("lan", "LAN", "10.0.0.1"), "http://10.0.0.1:8080/");
            assertEquals(1, components(catalog.page, JLabel.class)
                    .filter(l -> Language.tr("Нет превью", "No preview").equals(l.getText())).count());
            assertEquals(1, components(catalog.page, JTextArea.class).filter(a -> !a.getText().isEmpty()).count());
        });
    }

    private static <T> Stream<T> components(Container parent, Class<T> type) {
        return Arrays.stream(parent.getComponents()).flatMap(child -> {
            if (type.isInstance(child)) return Stream.of(type.cast(child));
            return child instanceof Container nested ? components(nested, type) : Stream.empty();
        });
    }
}
