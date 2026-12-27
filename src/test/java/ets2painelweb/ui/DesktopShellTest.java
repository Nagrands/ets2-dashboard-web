package ets2painelweb.ui;

import ets2painelweb.Language;
import ets2painelweb.config.PersistedSettings;
import ets2painelweb.web.MapControl;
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
                for (String theme : new String[]{"dark", "light", "system"}) {
                    assertTrue(ThemeManager.apply(theme));
                    for (String lang : new String[]{"ru", "en"}) {
                        Language.select(lang);
                        var view = new OverviewPanel(() -> {}, () -> {}, false);
                        var current = new AtomicReference<DesktopShell.Page>();
                        var root = DesktopShell.build(MainWindow.loadIcon(), MainWindow.titleMenu(new JMenu("Help")),
                                WindowComponents.scrollPage(view.page), new JLabel(Language.tr("В сети", "Online")), 25555,
                                DesktopShell.Page.OVERVIEW, current::set);
                        var buttons = components(root, JToggleButton.class).toList();
                        assertEquals(8, buttons.size());
                        for (var button : buttons) {
                            assertNotNull(button.getIcon());
                            button.doClick(0);
                            assertEquals(button.getText(), DesktopShell.pageName(current.get()));
                        }
                        buttons.getFirst().doClick(0);
                        var log = new EventLog(() -> {});
                        view.connection.updateCounts(new ets2painelweb.web.WebServer.Connections(2, 3));
                        view.map.update(Language.tr("Чтение секторов", "Reading sectors"), 64, false, "64%");
                        view.health(new ets2painelweb.catalog.PanelHealth(15, 15, java.util.List.of()));
                        log.addKey(new GameKeyPressService.KeyEvent("12:30:12", "127.0.0.1", "hazard", "H",
                                GameKeyPressService.Result.OK));
                        view.updateEvents(log);
                        assertTrue(components(root, JLabel.class).anyMatch(l -> l.getText() != null
                                && l.getText().endsWith("[H]") && l.getToolTipText().contains("hazard")));
                        var lan = new Ipv4NetworkInterface("lan", "Ethernet", "10.0.0.2");
                        view.updateAddress(lan, "");
                        assertEquals(Language.tr("Сервер недоступен", "Server unavailable"), view.badge.getText());
                        view.updateAddress(lan, "http://10.0.0.2:25555/");
                        assertEquals(Language.tr("Сервер работает", "Server running"), view.badge.getText());
                        root.setSize(1366, 768);
                        layout(root);
                        assertTrue(view.connection.status.getWidth() >= view.connection.status.getPreferredSize().width);
                        for (Status status : Status.values()) {
                            view.updateStatus(status, "ETS2");
                            root.setSize(800, 560);
                            layout(root);
                            var image = new BufferedImage(800, 560, BufferedImage.TYPE_INT_RGB);
                            Graphics2D g = image.createGraphics();
                            try { root.printAll(g); } finally { g.dispose(); }
                            assertTrue(view.connection.getWidth() > 0);
                            var toggle = components(root, JButton.class).filter(b -> b.getIcon() == DashboardIcon.SIDEBAR).findFirst().orElseThrow();
                            assertTrue(buttons.stream().allMatch(b -> b.getText() != null));
                            var settings = buttons.getLast();
                            assertSame(settings.getParent(), toggle.getParent());
                            assertTrue(toggle.getX() >= settings.getX() + settings.getWidth());
                            root.putClientProperty("currentPage", DesktopShell.Page.SETTINGS);
                            assertTrue(settings.isSelected());
                            root.putClientProperty("currentPage", DesktopShell.Page.OVERVIEW);
                            toggle.doClick(0);
                            assertTrue(buttons.stream().allMatch(b -> b.getText() == null && b.getToolTipText() != null));
                            root.setSize(820, 690);
                            layout(root);
                            assertTrue(buttons.stream().allMatch(b -> b.getText() == null));
                            assertTrue(toggle.getY() + toggle.getHeight() <= settings.getY());
                            assertTrue(toggle.getWidth() >= 32 && settings.getWidth() >= 32);
                            toggle.doClick(0);
                            root.setSize(1024, 704);
                            layout(root);
                            assertTrue(buttons.stream().allMatch(b -> b.getToolTipText().equals(b.getText())));
                            String output = System.getProperty("dashboard.preview");
                            if (output != null && status == Status.CONNECTED) {
                                var shot = new BufferedImage(1024,704,BufferedImage.TYPE_INT_RGB);
                                var gr = shot.createGraphics();
                                root.printAll(gr);
                                gr.dispose();
                                try { javax.imageio.ImageIO.write(shot,"png",new java.io.File(output, theme + "-" + lang + ".png")); }
                                catch (java.io.IOException ex) { throw new RuntimeException(ex); }
                            }
                        }
                    }
                }
            } finally {
                assertDoesNotThrow(() -> UIManager.setLookAndFeel(original));
                Language.select(language);
            }
        });
    }

    @Test void networkAndTrayFollowDesktopThemeAndLanguage() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            String language = Language.tr("ru", "en");
            LookAndFeel original = UIManager.getLookAndFeel();
            try {
                for (String theme : new String[]{"dark", "light", "system"}) {
                    assertTrue(ThemeManager.apply(theme));
                    for (String lang : new String[]{"ru", "en"}) {
                        Language.select(lang);
                        var editor = new NetworkEditor(new JComboBox<>(), () -> {}, () -> {}, () -> {});
                        editor.reset("127.0.0.1", 25555, Ipv4NetworkInterface.listActiveLocalNetworkFirst());
                        var card = editor.panel(false);
                        card.setSize(520, card.getPreferredSize().height);
                        layout(card);
                        assertTrue(editor.port.getWidth() > 0);
                        assertTrue(components(card, JButton.class).anyMatch(b ->
                                Language.tr("Применить", "Apply").equals(b.getText())));
                        if (GraphicsEnvironment.isHeadless()) continue;
                        var menu = new TrayMenu(Language.tr("Сервер запущен", "Server running"), "127.0.0.1:25555", true);
                        try {
                            var called = new java.util.concurrent.atomic.AtomicBoolean();
                            menu.action(Language.tr("Открыть панель в браузере", "Open dashboard in browser"),
                                    DashboardIcon.OPEN, true, () -> called.set(true));
                            menu.separator();
                            menu.action(Language.tr("Выход", "Exit"), DashboardIcon.EXIT, false, () -> fail());
                            menu.pack();
                            var actions = components(menu.getContentPane(), JButton.class).toList();
                            assertEquals(2, actions.size());
                            assertFalse(actions.getLast().isEnabled());
                            assertTrue(actions.getFirst().getWidth() >= actions.getFirst().getPreferredSize().width);
                            actions.getFirst().doClick(0);
                            assertTrue(called.get());
                            assertFalse(menu.isDisplayable());
                        } finally { menu.dispose(); }
                    }
                }
            } finally {
                assertDoesNotThrow(() -> UIManager.setLookAndFeel(original));
                Language.select(language);
            }
        });
    }

    @Test void mapsFitNarrowWindowInBothLanguages() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            String original = Language.tr("ru","en");
            try {
                for (String lang : new String[]{"ru","en"}) {
                    Language.select(lang);
                    var maps = new MapControl() {
                        @Override public Snapshot snapshot() {
                            return new Snapshot("updating",new Progress("sectors",250,1000),
                                    java.nio.file.Path.of("very-long-path".repeat(12)),java.nio.file.Path.of("maps/ets2"),
                                    java.util.List.of("dlc_balt.scs"),java.util.List.of(),"",false);
                        }
                        @Override public void rebuild(String folder,String manual) { fail(); }
                    };
                    var panel = new MapsPanel(maps,new PersistedSettings(),f->fail());
                    var scroll = WindowComponents.scrollPage(panel.page);
                    scroll.setSize(580,410);
                    layout(scroll);
                    assertFalse(scroll.getHorizontalScrollBar().isVisible());
                    var bar = components(panel.page,JProgressBar.class).findFirst().orElseThrow();
                    assertEquals(25,bar.getValue());
                    assertTrue(bar.getString().contains("250 / 1000"));
                    assertTrue(components(panel.page,JLabel.class).anyMatch(l ->
                            Language.tr("Чтение секторов","Reading sectors").equals(l.getText())));
                }
            } finally { Language.select(original); }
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
