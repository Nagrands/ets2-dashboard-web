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
        JPanel wrapper = new JPanel(new BorderLayout());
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
        box.setBorder(new EmptyBorder(13, 14, 13, 14) {
            @Override public void paintBorder(Component c, Graphics graphics, int x, int y, int width, int height) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(borderColor());
                g.drawRoundRect(x, y, width - 1, height - 1, 22, 22);
                g.dispose();
            }
        });
        return box;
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
            b.setBackground(new Color(37, 99, 235));
            b.setForeground(Color.WHITE);
        }
        return b;
    }

    static JTextField readOnlyField() {
        JTextField field = new JTextField(22);
        field.setEditable(false);
        return field;
    }

    static Color mutedColor() {
        return ThemeManager.isDark() ? new Color(0xa6aec9) : new Color(0x526179);
    }

    static Color borderColor() {
        return ThemeManager.isDark() ? new Color(0x444859) : new Color(211, 216, 225);
    }

    static Color successColor() {
        return ThemeManager.isDark() ? new Color(0xa6e3a1) : new Color(0, 115, 64);
    }

    static Color warningColor() {
        return ThemeManager.isDark() ? new Color(255, 199, 105) : new Color(155, 84, 0);
    }

}
