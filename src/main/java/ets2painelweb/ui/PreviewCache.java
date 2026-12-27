package ets2painelweb.ui;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.FileTime;
import java.util.LinkedHashMap;

/** One bounded cache per window. All filesystem and image work runs off the EDT. */
final class PreviewCache {
    static final int WIDTH = 316, HEIGHT = 170;
    private record Entry(FileTime modified, long size, BufferedImage image) {}
    private final LinkedHashMap<Path, Entry> cache = new LinkedHashMap<>(32, .75f, true);

    synchronized BufferedImage read(Path file) {
        if (EventQueue.isDispatchThread()) throw new IllegalStateException("Preview read on EDT");
        try {
            if (!Files.isRegularFile(file)) file = file.resolveSibling("dashboard.jpg");
            var modified = Files.getLastModifiedTime(file);
            long size = Files.size(file);
            var prior = cache.get(file);
            if (prior != null && modified.equals(prior.modified()) && prior.size() == size) return prior.image();
            var source = ImageIO.read(file.toFile());
            if (source == null) return null;
            var scaled = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
            var graphics = scaled.createGraphics();
            try {
                graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                double ratio = Math.min((double) WIDTH / source.getWidth(), (double) HEIGHT / source.getHeight());
                int w = (int) (source.getWidth() * ratio), h = (int) (source.getHeight() * ratio);
                graphics.drawImage(source, (WIDTH-w)/2, (HEIGHT-h)/2, w, h, null);
            } finally { graphics.dispose(); }
            cache.put(file, new Entry(modified, size, scaled));
            if (cache.size() > 64) cache.pollFirstEntry();
            return scaled;
        } catch (IOException | IllegalArgumentException ignored) {
            return null;
        }
    }
}
