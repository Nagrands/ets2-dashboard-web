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
                        assertFalse(auto.isSelected());
                        auto.doClick(0);
                    }
                    assertTrue(auto.isSelected());
                    components(page, JButton.class).filter(b -> b.getText().equals(Language.tr("Открыть релиз", "Open release")))
                            .findFirst().orElseThrow().doClick(0);
                    assertEquals(ReleaseCheck.PAGE, opened.getAndSet(null));
                }
            } finally {
                Language.select(original);
            }
        });
        assertTrue(PersistedSettings.load(file).checkUpdatesOnStartup);
    }

    private static <T> Stream<T> components(Container parent, Class<T> type) {
        return Arrays.stream(parent.getComponents()).flatMap(child -> {
            if (type.isInstance(child)) return Stream.of(type.cast(child));
            return child instanceof Container nested ? components(nested, type) : Stream.empty();
        });
    }
}
