package ets2painelweb.ui;

import ets2painelweb.Language;
import ets2painelweb.keys.GameKeyPressService;
import ets2painelweb.telemetry.TelemetryJsonSource.Status;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class DesktopShellTest {
    @Test void desktopAndTrayIconsAreDistinct() throws Exception {
        assertEquals(128, MainWindow.loadIcon().getWidth(null));
        try (var in = MainWindow.class.getResourceAsStream("/tray-icon.png")) {
            assertNotNull(in);
            assertEquals(64, ImageIO.read(in).getWidth());
        }
    }

    @Test void rendersBothLanguagesAndKeepsNavigationAndRecentEvents() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            String language = Language.tr("ru", "en");
            LookAndFeel original = UIManager.getLookAndFeel();
            try {
                for (String theme : new String[]{"dark", "light"}) {
                    assertTrue(ThemeManager.apply(theme));
                    for (String lang : new String[]{"ru", "en"}) {
                        Language.select(lang);
                        var view = new OverviewPanel(() -> {}, () -> {}, false);
                        var current = new AtomicReference<DesktopShell.Page>();
                        var root = DesktopShell.build(MainWindow.loadIcon(), new JMenuBar(),
                                WindowComponents.scrollPage(view.page), new JLabel(), 25555,
                                DesktopShell.Page.OVERVIEW, current::set);
                        var buttons = components(root, JToggleButton.class).toList();
                        assertEquals(7, buttons.size());
                        for (var button : buttons) {
                            assertNotNull(button.getIcon());
                            button.doClick(0);
                            assertEquals(button.getText(), DesktopShell.pageName(current.get()));
                        }
                        var log = new EventLog(() -> {});
                        log.addKey(new GameKeyPressService.KeyEvent("12:30:12", "127.0.0.1", "hazard", "H",
                                GameKeyPressService.Result.OK));
                        view.updateEvents(log);
                        assertTrue(components(root, JLabel.class).anyMatch(l -> l.getText() != null
                                && l.getText().endsWith("[H]") && l.getToolTipText().contains("hazard")));
                        view.connection.updateAddress(new Ipv4NetworkInterface("lan", "Ethernet", "10.0.0.2"),
                                "http://10.0.0.2:25555/");
                        for (Status status : Status.values()) {
                            view.updateStatus(status, "ETS2");
                            root.setSize(800, 560);
                            layout(root);
                            var image = new BufferedImage(800, 560, BufferedImage.TYPE_INT_RGB);
                            Graphics2D g = image.createGraphics();
                            try { root.printAll(g); } finally { g.dispose(); }
                            assertTrue(view.connection.getWidth() > 0);
                        }
                    }
                }
            } finally {
                assertDoesNotThrow(() -> UIManager.setLookAndFeel(original));
                Language.select(language);
            }
        });
    }

    private static void layout(Container root) {
        root.doLayout();
        for (Component child : root.getComponents()) if (child instanceof Container container) layout(container);
    }

    private static <T> Stream<T> components(Container parent, Class<T> type) {
        return Arrays.stream(parent.getComponents()).flatMap(child -> {
            if (type.isInstance(child)) return Stream.of(type.cast(child));
            return child instanceof Container nested ? components(nested, type) : Stream.empty();
        });
    }
}
