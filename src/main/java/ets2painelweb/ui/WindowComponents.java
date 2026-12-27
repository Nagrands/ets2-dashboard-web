package ets2painelweb.ui;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/** Shared desktop layout, card and button styling. */
final class WindowComponents {
    private WindowComponents() {}

    static JPanel page(String title, String subtitle) {
        return page(title, subtitle, false);
    }

    static JPanel warningPage(String title, String subtitle) {
        return page(title, subtitle, true);
    }

    private static JPanel page(String title, String subtitle, boolean warning) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(new EmptyBorder(16, 16, 4, 16));
        JLabel heading = label(title, 28, true);
        heading.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(heading);
        if (subtitle.isEmpty()) {
            p.add(Box.createVerticalStrut(10));
            return p;
        }
        JLabel sub = new JLabel(subtitle);
        sub.setFont(ThemeManager.font(false, 14));
        sub.setForeground(warning ? warningColor() : mutedColor());
        if (warning) sub.setIcon(DashboardIcon.WARNING);
        sub.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(Box.createVerticalStrut(4));
        p.add(sub);
        p.add(Box.createVerticalStrut(16));
        return p;
    }

    static JScrollPane scrollPage(JPanel panel) {
        // A scrollable viewport prevents the content becoming inaccessible at small sizes/HiDPI.
        JPanel wrapper = new JPanel(new BorderLayout()) {
            @Override public Dimension getPreferredSize() {
                if (!(getParent() instanceof JViewport viewport) || viewport.getWidth() <= 0)
                    return super.getPreferredSize();
                Insets insets = panel.getInsets();
                for (Component component : panel.getComponents()) {
                    if (component instanceof CardPair pair && pair.arrange(viewport.getWidth() - insets.left - insets.right))
                        panel.invalidate();
                }
                return new Dimension(viewport.getWidth(), panel.getPreferredSize().height);
            }
        };
        wrapper.add(panel, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(wrapper);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        return scroll;
    }

    static void addSection(JPanel page, JComponent content) {
        content.setAlignmentX(Component.LEFT_ALIGNMENT);
        content.setMaximumSize(new Dimension(Integer.MAX_VALUE, Short.MAX_VALUE));
        page.add(content);
        page.add(Box.createVerticalStrut(12));
    }

    /** Use two columns only when both cards have room for their actions. */
    static void pair(JPanel page, int threshold, JPanel first, JPanel second) {
        pair(page, threshold, .5, first, second);
    }

    static void pair(JPanel page, int threshold, double fraction, JPanel first, JPanel second) {
        var pair = new CardPair(threshold, fraction);
        pair.add(first);
        pair.add(second);
        pair.setAlignmentX(Component.LEFT_ALIGNMENT);
        page.add(pair);
        page.add(Box.createVerticalStrut(12));
    }

    private static final class CardPair extends JPanel {
        private final int threshold;

        private final double fraction;
        private boolean stacked;

        CardPair(int threshold, double fraction) {
            super(null);
            this.threshold = threshold;
            this.fraction = fraction;
        }

        boolean arrange(int width) {
            if (stacked == (width < threshold)) return false;
            stacked = !stacked;
            invalidate();
            return true;
        }

        @Override public Dimension getPreferredSize() {
            Dimension a = getComponent(0).getPreferredSize(), b = getComponent(1).getPreferredSize();
            return new Dimension(1, stacked ? a.height + b.height + 14 : Math.max(a.height, b.height));
        }

        @Override public void doLayout() {
            Component a = getComponent(0), b = getComponent(1);
            if (stacked) {
                int h = a.getPreferredSize().height;
                a.setBounds(0, 0, getWidth(), h);
                b.setBounds(0, h + 14, getWidth(), b.getPreferredSize().height);
            } else {
                int w = (int)((getWidth() - 14) * fraction);
                a.setBounds(0, 0, w, getHeight());
                b.setBounds(w + 14, 0, getWidth() - w - 14, getHeight());
            }
        }

        @Override public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
        }
    }

    static JPanel card(String title, JComponent... contents) {
        JPanel box = new JPanel();
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        JLabel heading = label(title, 18, true);
        heading.setAlignmentX(Component.LEFT_ALIGNMENT);
        box.add(heading);
        for (JComponent child : contents) {
            box.add(Box.createVerticalStrut(8));
            child.setAlignmentX(Component.LEFT_ALIGNMENT);
            if (child instanceof JPanel && child.getLayout() instanceof FlowLayout)
                child.setMaximumSize(new Dimension(Integer.MAX_VALUE, Short.MAX_VALUE));
            else child.setMaximumSize(new Dimension(Integer.MAX_VALUE, Math.max(child.getPreferredSize().height, 20)));
            box.add(child);
        }
        return framed(box);
    }

    static JPanel framed(JPanel box) {
        surface(box, new Color(ThemeManager.isDark() ? 0x14202b : 0xffffff));
        box.setOpaque(false);
        box.setBorder(new EmptyBorder(14, 18, 14, 18) {
            @Override public void paintBorder(Component c, Graphics graphics, int x, int y, int width, int height) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(borderColor());
                g.drawRoundRect(x, y, width - 1, height - 1, 22, 22);
                g.dispose();
            }
        });
        JPanel shell = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(box.getBackground());
                g.fillRoundRect(0, 0, getWidth(), getHeight(), 22, 22);
                g.dispose();
            }
        };
        shell.setOpaque(false);
        shell.add(box);
        return shell;
    }

    static void surface(JPanel panel, Color color) {
        panel.setBackground(color);
        for (Component child : panel.getComponents())
            if (child instanceof JPanel p) surface(p, color);
    }

    static JPanel actions(JButton... buttons) {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEADING, 3, 0)) {
            @Override public Dimension getPreferredSize() {
                Dimension size = super.getPreferredSize();
                if (isPreferredSizeSet() || getWidth() <= 0 || size.width <= getWidth()) return size;
                FlowLayout flow = (FlowLayout)getLayout();
                int gap = flow.getHgap(), used = 0, lines = 1, height = 0;
                for (Component child : getComponents()) {
                    if (!child.isVisible()) continue;
                    Dimension d = child.getPreferredSize();
                    if (used > 0 && used + d.width > getWidth() - 2*gap) {
                        lines++;
                        used = 0;
                    }
                    used += d.width + gap;
                    height = Math.max(height, d.height);
                }
                return new Dimension(size.width, lines * height);
            }
            @Override public void setBounds(int x, int y, int width, int height) {
                boolean resized = getWidth() != width;
                super.setBounds(x, y, width, height);
                if (resized && !isPreferredSizeSet()) revalidate();
            }
        };
        panel.setOpaque(false);
        for (JButton button : buttons) panel.add(button);
        return panel;
    }

    static JLabel label(String text, float size, boolean bold) {
        JLabel label = new JLabel(text);
        label.setFont(ThemeManager.font(bold, Math.max(13, size)));
        return label;
    }

    static JButton button(String title, Runnable action) {
        JButton button = new JButton(title) {
            @Override public Dimension getPreferredSize() {
                Dimension size = super.getPreferredSize();
                if (!isPreferredSizeSet()) size.height = 32;
                return size;
            }
        };
        button.setFont(ThemeManager.font(true, 14));
        button.putClientProperty("JButton.buttonType", "borderless");
        button.setForeground(accent());
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setIcon(switch (title) {
            case "Добавить команду", "Add command" -> DashboardIcon.PLUS;
            case "Ещё", "More" -> DashboardIcon.MORE;
            case "Копировать", "Copy" -> DashboardIcon.COPY;
            case "QR-код", "QR code" -> DashboardIcon.QR;
            case "Папка", "Folder", "Папка приложения", "App folder", "Папка карты", "Map folder", "Выбрать папку…", "Choose folder…" -> DashboardIcon.FOLDER;
            case "Открыть", "Open", "Открыть релиз", "Open release", "Открыть JSON", "Open JSON" -> DashboardIcon.OPEN;
            case "Проверить снова", "Check again", "Проверить сейчас", "Check now", "Пересобрать карту", "Rebuild map" -> DashboardIcon.RESTART;
            case "Применить", "Apply" -> DashboardIcon.CHECK;
            default -> null;
        });
        if (title.startsWith("Удалить") || title.startsWith("Remove") || title.startsWith("Очистить") || title.startsWith("Clear all")) {
            button.setIcon(DashboardIcon.TRASH);
            button.setForeground(new Color(ThemeManager.isDark() ? 0xff9797 : 0xb52235));
        }
        button.addActionListener(e -> action.run());
        return button;
    }

    static JButton primaryButton(String title, Runnable action) {
        JButton b = button(title, action);
        primary(b, true);
        return b;
    }

    static Color accent() {
        return new Color(ThemeManager.isDark() ? 0x64dfcc : 0x00766b);
    }

    static void primary(JButton b, boolean active) {
        b.putClientProperty("JButton.buttonType", active ? null : "borderless");
        b.setBackground(active ? accent() : UIManager.getColor("Button.background"));
        b.setForeground(active ? (ThemeManager.isDark() ? new Color(0x08251f) : Color.WHITE) : accent());
    }

    static JPanel stack(JComponent... children) {
        JPanel column = new JPanel();
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
        for (JComponent child : children) {
            if (column.getComponentCount() != 0) column.add(Box.createVerticalStrut(8));
            child.setAlignmentX(Component.LEFT_ALIGNMENT);
            column.add(child);
        }
        return column;
    }

    static final class SwitchIcon implements Icon {
        public int getIconWidth() { return 44; }
        public int getIconHeight() { return 24; }
        public void paintIcon(Component c, Graphics graphics, int x, int y) {
            Graphics2D g = (Graphics2D) graphics.create();
            boolean on = ((AbstractButton)c).isSelected();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(!c.isEnabled() ? borderColor() : on ? accent() : mutedColor());
            g.fillRoundRect(x, y, 44, 24, 24, 24);
            g.setColor(ThemeManager.isDark() ? Color.BLACK : Color.WHITE);
            g.fillOval(x + (on ? 23 : 3), y + 3, 18, 18);
            g.dispose();
        }
    }

    static JPanel choices(String[] captions, int selected, java.util.function.IntConsumer choose) {
        JPanel strip = new JPanel(new GridLayout(1, 1, 4, 4));
        if (captions.length > 2) {
            strip.addComponentListener(new java.awt.event.ComponentAdapter() {
                @Override public void componentResized(java.awt.event.ComponentEvent e) {
                    GridLayout grid = (GridLayout)strip.getLayout();
                    int rows = strip.getWidth() < 780 ? captions.length : 1;
                    if (rows == grid.getRows()) return;
                    grid.setRows(rows);
                    strip.setMaximumSize(new Dimension(Integer.MAX_VALUE, strip.getPreferredSize().height));
                    strip.revalidate();
                }
            });
        }
        ButtonGroup group = new ButtonGroup();
        for (int i = 0; i < captions.length; i++) {
            int index = i;
            JToggleButton option = new JToggleButton(captions[i]);
            option.setMargin(new Insets(3, 8, 3, 8));
            option.setFont(ThemeManager.font(true, 14));
            option.addItemListener(e -> {
                option.setIcon(option.isSelected() ? DashboardIcon.CHECK : null);
                option.setForeground(option.isSelected() ? accent() : UIManager.getColor("Label.foreground"));
            });
            option.setSelected(i == selected);
            option.addActionListener(e -> choose.accept(index));
            group.add(option);
            strip.add(option);
        }
        return strip;
    }

    static JTextField readOnlyField() {
        JTextField field = new JTextField(22);
        field.setEditable(false);
        field.setBackground(new Color(ThemeManager.isDark() ? 0x0b121b : 0xf1f5f8));
        field.setMargin(new Insets(7, 10, 7, 10));
        return field;
    }

    static Color mutedColor() {
        return ThemeManager.isDark() ? new Color(0x9eb2c1) : new Color(0x526179);
    }

    static Color borderColor() {
        return ThemeManager.isDark() ? new Color(0x30414e) : new Color(211, 216, 225);
    }

    static Color successColor() {
        return ThemeManager.isDark() ? new Color(0x81e2bd) : new Color(0, 115, 64);
    }

    static Color warningColor() {
        return ThemeManager.isDark() ? new Color(255, 199, 105) : new Color(155, 84, 0);
    }

}
