package ets2painelweb.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.Path2D;

/** Small line icons drawn in logical pixels so they follow the display scale and theme. */
enum DashboardIcon implements Icon {
    OVERVIEW, PANELS, MAPS, NETWORK, KEYS, PLUGINS, LOGS, SETTINGS, GAME, SIGNAL, COPY, OPEN, SEARCH, FOLDER, CHECK, RESTART, EXIT, DOT, INFO, WARNING, SIDEBAR, QR, TRASH;

    @Override public int getIconWidth() { return this == DOT ? 12 : 16; }
    @Override public int getIconHeight() { return getIconWidth(); }

    @Override public void paintIcon(Component c, Graphics graphics, int x, int y) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.translate(x, y);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setStroke(new BasicStroke(1.55f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(c.getForeground());
        switch (this) {
            case SIDEBAR -> { g.drawRoundRect(1, 2, 14, 12, 3, 3); g.drawLine(6, 2, 6, 14); }
            case QR -> { g.drawRect(1, 1, 5, 5); g.drawRect(10, 1, 5, 5); g.drawRect(1, 10, 5, 5); path(g, 10, 10, 12, 10, 12, 13, 15, 13, 15, 15); }
            case TRASH -> { path(g, 3, 4, 4, 15, 12, 15, 13, 4); path(g, 1, 4, 15, 4); path(g, 6, 3, 6, 1, 10, 1, 10, 3); }
            case SEARCH -> {
                g.drawOval(1, 1, 9, 9);
                g.drawLine(9, 9, 14, 14);
            }
            case FOLDER -> path(g, 1, 3, 6, 3, 8, 5, 15, 5, 15, 14, 1, 14, 1, 3);
            case OVERVIEW -> {
                g.drawRoundRect(2, 2, 5, 6, 1, 1);
                g.drawRoundRect(10, 2, 4, 3, 1, 1);
                g.drawRoundRect(2, 11, 5, 3, 1, 1);
                g.drawRoundRect(10, 8, 4, 6, 1, 1);
            }
            case PANELS -> {
                path(g, 13, 5, 13, 2, 1, 2, 1, 10, 7, 10);
                path(g, 5, 10, 5, 13);
                path(g, 3, 13, 7, 13);
                g.drawRoundRect(10, 7, 5, 8, 2, 2);
            }
            case MAPS -> {
                path(g, 1, 4, 6, 2, 10, 4, 15, 2, 15, 12, 10, 14, 6, 12, 1, 14, 1, 4);
                path(g, 6, 2, 6, 12);
                path(g, 10, 4, 10, 14);
            }
            case NETWORK -> {
                g.drawOval(6, 1, 4, 4);
                g.drawOval(1, 11, 4, 4);
                g.drawOval(11, 11, 4, 4);
                path(g, 3, 11, 3, 8, 13, 8, 13, 11);
                path(g, 8, 5, 8, 8);
            }
            case KEYS -> {
                g.drawRoundRect(1, 3, 14, 10, 3, 3);
                for (int i = 4; i <= 12; i += 4) path(g, i, 6, i + .3, 6);
                path(g, 5, 10, 11, 10);
            }
            case PLUGINS -> {
                Path2D p = new Path2D.Double();
                p.moveTo(2, 4); p.lineTo(6, 4); p.curveTo(4, 0, 12, 0, 10, 4);
                p.lineTo(13, 4); p.lineTo(13, 7); p.curveTo(17, 5, 17, 13, 13, 11);
                p.lineTo(13, 14); p.lineTo(9, 14); p.curveTo(11, 10, 4, 10, 6, 14);
                p.lineTo(2, 14); p.lineTo(2, 11); p.curveTo(6, 13, 6, 5, 2, 7);
                p.closePath(); g.draw(p);
            }
            case LOGS -> {
                path(g, 4, 14, 4, 4, 1, 4, 1, 2, 12, 2, 12, 11);
                path(g, 4, 14, 15, 14, 15, 11, 7, 11, 7, 14);
                for (int i : new int[]{5, 8}) path(g, 7, i, 10, i);
            }
            case SETTINGS -> {
                g.drawOval(5, 5, 6, 6);
                Path2D p = new Path2D.Double();
                for (int i = 0; i < 32; i++) {
                    double a = i * Math.PI / 16, r = i % 4 < 2 ? 7.3 : 6;
                    double u = 8 + r * Math.cos(a), v = 8 + r * Math.sin(a);
                    if (i == 0) p.moveTo(u, v); else p.lineTo(u, v);
                }
                p.closePath(); g.draw(p);
            }
            case GAME -> {
                g.drawRoundRect(1, 2, 14, 9, 2, 2);
                path(g, 8, 11, 8, 15);
                path(g, 4, 15, 12, 15);
            }
            case SIGNAL -> {
                for (int i = 0; i < 4; i++) path(g, 2 + i * 4, 14, 2 + i * 4, 11 - i * 3);
            }
            case COPY -> {
                g.drawRoundRect(2, 5, 9, 9, 3, 3);
                path(g, 5, 5, 5, 2, 14, 2, 14, 11, 11, 11);
            }
            case OPEN -> {
                path(g, 7, 3, 3, 3, 3, 13, 13, 13, 13, 9);
                path(g, 9, 2, 14, 2, 14, 7);
                path(g, 14, 2, 8, 8);
            }
            case RESTART -> {
                g.drawArc(2, 2, 12, 12, 125, 290);
                path(g, 9, 4, 14, 4, 14, 0);
            }
            case EXIT -> {
                g.drawArc(2, 2, 12, 12, 125, 290);
                path(g, 8, 1, 8, 8);
            }
            case CHECK -> {
                g.drawOval(2, 2, 12, 12);
                path(g, 5, 8, 7, 10, 11, 5.5);
            }
            case DOT -> g.fillOval(1, 1, 10, 10);
            case INFO, WARNING -> {
                g.drawOval(2, 2, 12, 12);
                path(g, 8, 5, 8, 8.5); path(g, 8, 11, 8, 11.1);
            }
        }
        g.dispose();
    }

    private static void path(Graphics2D g, double... xy) {
        Path2D line = new Path2D.Double();
        line.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) line.lineTo(xy[i], xy[i + 1]);
        g.draw(line);
    }
}
