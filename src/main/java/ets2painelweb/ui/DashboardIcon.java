package ets2painelweb.ui;

import com.github.weisj.jsvg.SVGDocument;
import com.github.weisj.jsvg.attributes.ViewBox;
import com.github.weisj.jsvg.parser.SVGLoader;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.Objects;

/** Lucide 0.468.0, bundled for offline use. Each asset is parsed once. */
enum DashboardIcon implements Icon {
    OVERVIEW("layout-dashboard"),
    PANELS("monitor-smartphone"),
    MAPS("map"),
    NETWORK("network"),
    KEYS("keyboard"),
    PLUGINS("puzzle"),
    LOGS("scroll-text"),
    SETTINGS("settings"),
    GAME("monitor"),
    SIGNAL("signal"),
    COPY("copy"),
    OPEN("external-link"),
    SEARCH("search"),
    FOLDER("folder"),
    CHECK("circle-check"),
    RESTART("refresh-cw"),
    EXIT("log-out"),
    ERROR("circle-x"),
    DOT("circle"),
    INFO("info"),
    WARNING("circle-alert"),
    SIDEBAR("panel-left"),
    QR("qr-code"),
    TRASH("trash-2"),
    MORE("ellipsis"),
    MINIMIZE("minus"),
    MAXIMIZE("square"),
    RESTORE("copy"),
    CLOSE("x"),
    UP("arrow-up"),
    DOWN("arrow-down"),
    RIGHT("arrow-right"),
    PLUS("plus"),
    STAR("star"),
    EXPAND("chevron-right"),
    COLLAPSE("chevron-down");

    private final SVGDocument document;
    private BufferedImage raster;
    private Color tint;

    DashboardIcon(String name) {
        var url = Objects.requireNonNull(DashboardIcon.class.getResource("/lucide/" + name + ".svg"));
        document = Objects.requireNonNull(new SVGLoader().load(url), name);
    }

    @Override public int getIconWidth() { return this == DOT ? 12 : 16; }
    @Override public int getIconHeight() { return getIconWidth(); }

    @Override public void paintIcon(Component c, Graphics graphics, int x, int y) {
        int size = getIconWidth();
        int pixels = Math.max(1, (int) Math.round(size * ((Graphics2D)graphics).getTransform().getScaleX()));
        Color color = c.getForeground();
        // JSVG resolves currentColor to black. Tint the alpha mask at the device resolution.
        if (raster == null || raster.getWidth() != pixels || !color.equals(tint)) {
            BufferedImage image = new BufferedImage(pixels, pixels, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                document.render(c, g, new ViewBox(0, 0, pixels, pixels));
                g.setComposite(AlphaComposite.SrcIn);
                g.setColor(color);
                g.fillRect(0, 0, pixels, pixels);
            } finally {
                g.dispose();
            }
            raster = image;
            tint = color;
        }
        graphics.drawImage(raster, x, y, size, size, null);
    }

    // FlatLaf owns the full hit target and the native window actions.
    Icon titleButton() {
        return new Icon() {
            @Override public int getIconWidth() { return 44; }
            @Override public int getIconHeight() { return 32; }

            @Override public void paintIcon(Component c, Graphics graphics, int x, int y) {
                ButtonModel model = ((AbstractButton)c).getModel();
                if (model.isRollover() || model.isPressed() || model.isSelected()) {
                    boolean dark = ThemeManager.isDark();
                    Color fill = DashboardIcon.this == CLOSE
                            ? new Color(dark ? 0x952936 : 0xffc7cf)
                            : new Color(dark ? 0x30394b : 0xdce6fa);
                    Graphics2D g = (Graphics2D) graphics.create();
                    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    g.setColor(model.isPressed() ? fill.darker() : fill);
                    g.fillRoundRect(x + 2, y, 40, 32, 12, 12);
                    g.dispose();
                }
                DashboardIcon.this.paintIcon(c, graphics, x + 14, y + 8);
            }
        };
    }
}
