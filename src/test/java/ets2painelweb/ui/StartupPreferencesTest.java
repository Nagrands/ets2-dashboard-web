package ets2painelweb.ui;

import ets2painelweb.Language;
import ets2painelweb.config.PersistedSettings;
import ets2painelweb.setup.ReleaseCheck;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.*;
import java.awt.*;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class StartupPreferencesTest {
    @Test void updatePreferenceSurvivesRebuildAndReleaseButtonUsesProjectPage(@TempDir Path home) throws Exception {
        Path file = home.resolve("settings.json");
        var settings = PersistedSettings.load(file);
        var opened = new AtomicReference<String>();
        SwingUtilities.invokeAndWait(() -> {
            String original = Language.tr("ru", "en");
            try {
                var prefs = new StartupPreferences(settings, new EventLog(() -> {}), opened::set);
                for (String lang : new String[]{"ru", "en"}) {
                    Language.select(lang);
                    JPanel page = new JPanel();
                    prefs.addTo(page);
                    JCheckBox auto = components(page, JCheckBox.class)
                            .filter(b -> b.getText().equals(Language.tr("Проверять обновления при запуске",
                                    "Check for updates at startup"))).findFirst().orElseThrow();
                    if (lang.equals("ru")) {
                        assertTrue(auto.isSelected());
                        auto.doClick(0);
                    }
                    assertFalse(auto.isSelected());
                    components(page, JButton.class).filter(b -> b.getText().equals(Language.tr("Открыть релиз", "Open release")))
                            .findFirst().orElseThrow().doClick(0);
                    assertEquals(ReleaseCheck.PAGE, opened.getAndSet(null));
                }
            } finally {
                Language.select(original);
            }
        });
        assertFalse(PersistedSettings.load(file).checkUpdatesOnStartup);
    }

    @Test void notifiesOnceAcrossRestartsAndOnlyForNewerVersions(@TempDir Path home) throws Exception {
        Path file = home.resolve("settings.json");
        var first = new ReleaseCheck.Result(ReleaseCheck.Status.AVAILABLE, "5.2.0", "v5.2.0");
        var initial = new Window(file);
        initial.start(() -> first, true, true);
        SwingUtilities.invokeAndWait(() -> {
            String original = Language.tr("ru", "en");
            try {
                for (String lang : new String[]{"ru", "en"}) {
                    Language.select(lang);
                    var banner = initial.prefs.banner();
                    assertTrue(banner.isVisible());
                    assertNull(initial.tray.get());
                    assertEquals(Language.tr("Доступна новая версия ", "Update available: ") + "5.2.0",
                            components(banner, JLabel.class).findFirst().orElseThrow().getText());
                    components(banner, JButton.class).filter(b -> b.getText().equals(Language.tr("Открыть релиз", "Open release")))
                            .findFirst().orElseThrow().doClick(0);
                    assertEquals(first.page(), initial.opened.getAndSet(null));
                }
                var banner = initial.prefs.banner();
                components(banner, JButton.class).filter(b -> b.getText().equals(Language.tr("Закрыть", "Dismiss")))
                        .findFirst().orElseThrow().doClick(0);
                assertFalse(initial.prefs.banner().isVisible());
            } finally {
                Language.select(original);
            }
        });
        assertEquals("5.2.0", PersistedSettings.load(file).lastNotifiedVersion);
        for (var result : new ReleaseCheck.Result[]{first,
                new ReleaseCheck.Result(ReleaseCheck.Status.AVAILABLE, "5.1.9"),
                new ReleaseCheck.Result(ReleaseCheck.Status.CURRENT, "5.2.0")}) {
            var restart = new Window(file);
            restart.start(() -> result, true, true);
            assertFalse(restart.banner.isVisible());
            assertNull(restart.tray.get());
        }
        var offline = new Window(file);
        offline.start(() -> { throw new java.io.IOException(); }, false, true);
        assertNull(offline.tray.get());
        assertEquals("5.2.0", PersistedSettings.load(file).lastNotifiedVersion);
        var next = new Window(file);
        next.start(() -> new ReleaseCheck.Result(ReleaseCheck.Status.AVAILABLE, "5.3.0"), false, true);
        assertTrue(next.tray.get().contains("5.3.0"));
        SwingUtilities.invokeAndWait(() -> next.prefs.showPending(true, null));
        assertFalse(next.banner.isVisible());
        assertEquals("5.3.0", PersistedSettings.load(file).lastNotifiedVersion);
    }

    @Test void waitsForWindowWithoutTrayAndRespectsOptOut(@TempDir Path home) throws Exception {
        Path file = home.resolve("settings.json");
        var window = new Window(file);
        window.start(() -> new ReleaseCheck.Result(ReleaseCheck.Status.AVAILABLE, "5.2.0"), false, false);
        assertNull(PersistedSettings.load(file).lastNotifiedVersion);
        SwingUtilities.invokeAndWait(() -> window.prefs.showPending(true, null));
        assertTrue(window.banner.isVisible());
        assertTrue(PersistedSettings.load(file).update(draft -> draft.checkUpdatesOnStartup = false));
        SwingUtilities.invokeAndWait(() -> {
            var disabled = new StartupPreferences(PersistedSettings.load(file), new EventLog(() -> {}), url -> {},
                    () -> fail("Unexpected request"));
            var page = new JPanel();
            disabled.addTo(page);
            disabled.checkOnStartup(() -> fail("Unexpected notification"));
            assertTrue(checkButton(page).isEnabled());
        });
    }

    @Test void manualCheckStillReportsAlreadyNotifiedRelease(@TempDir Path home) throws Exception {
        var settings = PersistedSettings.load(home.resolve("settings.json"));
        assertTrue(settings.update(draft -> draft.lastNotifiedVersion = "5.2.0"));
        var finished = new CountDownLatch(1);
        var events = new EventLog(finished::countDown);
        SwingUtilities.invokeAndWait(() -> {
            var prefs = new StartupPreferences(settings, events, url -> {}, () ->
                    new ReleaseCheck.Result(ReleaseCheck.Status.AVAILABLE, "5.2.0", "v5.2.0"));
            var page = new JPanel();
            prefs.addTo(page);
            checkButton(page).doClick(0);
        });
        assertTrue(finished.await(5, TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(() -> assertTrue(events.latest().getFirst().toString().contains("5.2.0")));
    }

    private static JButton checkButton(JPanel page) {
        return components(page, JButton.class).filter(b -> b.getText().equals(Language.tr("Проверить сейчас", "Check now")))
                .findFirst().orElseThrow();
    }

    private static class Window {
        final AtomicReference<String> opened = new AtomicReference<>();
        final AtomicReference<String> tray = new AtomicReference<>();
        final Path file;
        StartupPreferences prefs;
        JPanel banner;

        Window(Path file) {
            this.file = file;
        }

        void start(Callable<ReleaseCheck.Result> request, boolean visible, boolean hasTray) throws Exception {
            var finished = new CountDownLatch(1);
            SwingUtilities.invokeAndWait(() -> {
                prefs = new StartupPreferences(PersistedSettings.load(file), new EventLog(() -> {}), opened::set, request);
                var page = new JPanel();
                prefs.addTo(page);
                banner = prefs.banner();
                checkButton(page).addPropertyChangeListener("enabled", e -> {
                    if (Boolean.TRUE.equals(e.getNewValue())) SwingUtilities.invokeLater(finished::countDown);
                });
                prefs.checkOnStartup(() -> prefs.showPending(visible, hasTray ? tray::set : null));
            });
            assertTrue(finished.await(5, TimeUnit.SECONDS));
        }
    }

    private static <T> Stream<T> components(Container parent, Class<T> type) {
        return Arrays.stream(parent.getComponents()).flatMap(child -> {
            if (type.isInstance(child)) return Stream.of(type.cast(child));
            return child instanceof Container nested ? components(nested, type) : Stream.empty();
        });
    }
}
