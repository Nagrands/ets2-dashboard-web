package ets2painelweb.ui;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/** Shared desktop layout, card and button styling. */
final class WindowComponents {
    private WindowComponents() {}

    static JPanel page(String title, String subtitle) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(new EmptyBorder(16, 16, 4, 16));
        JLabel heading = label(title, 26, true);
        heading.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(heading);
        JLabel sub = new JLabel(subtitle);
        sub.setForeground(mutedColor());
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
        content.setMaximumSize(new Dimension(Integer.MAX_VALUE, content.getPreferredSize().height));
        page.add(content);
        page.add(Box.createVerticalStrut(12));
    }

    /** Use two columns only when both cards have room for their actions. */
    static void pair(JPanel page, int threshold, JPanel first, JPanel second) {
        var pair = new CardPair(threshold);
        pair.add(first);
        pair.add(second);
        pair.setAlignmentX(Component.LEFT_ALIGNMENT);
        page.add(pair);
        page.add(Box.createVerticalStrut(12));
    }

    private static final class CardPair extends JPanel {
        private final int threshold;

        CardPair(int threshold) {
            super(new GridLayout(1, 2, 12, 12));
            this.threshold = threshold;
        }

        boolean arrange(int width) {
            GridLayout grid = (GridLayout) getLayout();
            int rows = width >= threshold ? 1 : 2;
            if (grid.getRows() == rows) return false;
            grid.setRows(rows);
            invalidate();
            return true;
        }

        @Override public Dimension getMaximumSize() {
            return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
        }
    }

    static JPanel card(String title, JComponent... contents) {
        JPanel box = new JPanel();
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        JLabel heading = label(title, 16, true);
        heading.setAlignmentX(Component.LEFT_ALIGNMENT);
        box.add(heading);
        for (JComponent child : contents) {
            box.add(Box.createVerticalStrut(8));
            child.setAlignmentX(Component.LEFT_ALIGNMENT);
            child.setMaximumSize(new Dimension(Integer.MAX_VALUE, child.getPreferredSize().height));
            box.add(child);
        }
        return framed(box);
    }

    static JPanel framed(JPanel box) {
        surface(box, new Color(ThemeManager.isDark() ? 0x14202b : 0xffffff));
        box.setOpaque(false);
        box.setBorder(new EmptyBorder(10, 15, 10, 15) {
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
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 0));
        panel.setOpaque(false);
        for (JButton button : buttons) panel.add(button);
        return panel;
    }

    static JLabel label(String text, float size, boolean bold) {
        JLabel label = new JLabel(text);
        label.setFont(label.getFont().deriveFont(bold ? Font.BOLD : Font.PLAIN, size));
        return label;
    }

    static JButton button(String title, Runnable action) {
        JButton button = new JButton(title);
        button.addActionListener(e -> action.run());
        return button;
    }

    static JButton primaryButton(String title, Runnable action) {
        JButton b = button(title, action);
        b.setFont(b.getFont().deriveFont(Font.BOLD));
        b.putClientProperty("JButton.buttonType", "roundRect");
        if (UIManager.getLookAndFeel() instanceof com.formdev.flatlaf.FlatLaf) {
            b.setBackground(new Color(0x64dfcc));
            b.setForeground(new Color(0x08251f));
        }
        return b;
    }

    static JTextField readOnlyField() {
        JTextField field = new JTextField(22);
        field.setEditable(false);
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
