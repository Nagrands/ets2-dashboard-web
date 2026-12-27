package ets2painelweb.config;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

public final class AppConfig {

    private final Path home;
    private volatile int port;
    private final boolean useTestTelemetry;
    private final boolean keysLanOnly;
    private final boolean keysAnyWindow;
    private final int keyPressMs;
    private final int keyReleaseMs;
    private final String broadcastUrl;
    private final int broadcastRateSeconds;
    private final String broadcastUserId;
    private final String broadcastUserPassword;

    private AppConfig(Path home, Properties properties) {
        this.home = home;
        this.port = clampedIntProperty(properties, "Port", 25555, 1, 65535);
        this.useTestTelemetry = Boolean.parseBoolean(properties.getProperty("UseTestTelemetry", "false").trim());
        this.keysLanOnly = Boolean.parseBoolean(properties.getProperty("KeysLanOnly", "true").trim());
        this.keysAnyWindow = Boolean.parseBoolean(properties.getProperty("KeysAnyWindow", "false").trim());
        this.keyPressMs = clampedIntProperty(properties, "KeyPressMs", 80, 10, 2000);
        this.keyReleaseMs = clampedIntProperty(properties, "KeyReleaseMs", 40, 0, 2000);
        this.broadcastUrl = properties.getProperty("BroadcastUrl", "").trim();
        this.broadcastRateSeconds = clampedIntProperty(properties, "BroadcastRate", 10, 1, 86400);
        this.broadcastUserId = properties.getProperty("BroadcastUserId", "");
        this.broadcastUserPassword = properties.getProperty("BroadcastUserPassword", "");
    }

    public static Path propertiesFile(Path programDirectory) {
        return programDirectory.resolve("config").resolve("app.properties");
    }

    public static AppConfig loadFromProgramDirectory(Path programDirectory) throws IOException {
        return loadFromProgramDirectory(programDirectory, new Properties());
    }

    public static AppConfig loadFromProgramDirectory(Path programDirectory, Properties overrides) throws IOException {
        Properties properties = new Properties();
        Path file = propertiesFile(programDirectory);
        if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                properties.load(reader);
            }
        }
        properties.putAll(overrides);
        return new AppConfig(programDirectory, properties);
    }

    public static AppConfig fromProperties(Path programDirectory, Properties properties) {
        return new AppConfig(programDirectory, properties);
    }

    public static Path detectProgramDirectory() {
        String explicitHome = System.getProperty("ets2painelweb.home");
        if (explicitHome != null && !explicitHome.isBlank()) return Paths.get(explicitHome).toAbsolutePath();
        String packagedExecutable = System.getProperty("jpackage.app-path");
        if (packagedExecutable != null && !packagedExecutable.isBlank())
            return Paths.get(packagedExecutable).toAbsolutePath().getParent();
        return Paths.get("").toAbsolutePath();
    }

    public static String version() {
        String manifestVersion = AppConfig.class.getPackage().getImplementationVersion();
        if (manifestVersion != null) return manifestVersion;
        try (InputStream in = AppConfig.class.getResourceAsStream("/version.txt")) {
            if (in != null) return new String(in.readAllBytes(), StandardCharsets.UTF_8).trim();
        } catch (IOException ignored) {
        }
        return "dev";
    }

    private static int clampedIntProperty(Properties properties, String key, int defaultValue, int min, int max) {
        try {
            int value = Integer.parseInt(properties.getProperty(key, String.valueOf(defaultValue)).trim());
            return Math.max(min, Math.min(max, value));
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public Path home() { return home; }
    public Path htmlDir() { return home.resolve("html"); }
    public Path configDir() { return home.resolve("config"); }
    public Path keysFile() { return configDir().resolve("keys.json"); }
    public Path pluginDll() { return home.resolve("plugins").resolve("ets2-telemetry-server.dll"); }
    public Path testTelemetryFile() { return home.resolve("Ets2TestTelemetry.json"); }
    public Path settingsFile() { return configDir().resolve("settings.json"); }

    public void setPort(int value) {
        if (value < 1 || value > 65535) throw new IllegalArgumentException("TCP");
        port = value;
    }

    public int port() { return port; }
    public boolean useTestTelemetry() { return useTestTelemetry; }
    public boolean keysLanOnly() { return keysLanOnly; }
    public boolean keysAnyWindow() { return keysAnyWindow; }
    public int keyPressMs() { return keyPressMs; }
    public int keyReleaseMs() { return keyReleaseMs; }
    public String broadcastUrl() { return broadcastUrl; }
    public int broadcastRateSeconds() { return broadcastRateSeconds; }
    public String broadcastUserId() { return broadcastUserId; }
    public String broadcastUserPassword() { return broadcastUserPassword; }
}
