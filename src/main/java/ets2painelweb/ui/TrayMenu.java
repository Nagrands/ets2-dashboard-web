package ets2painelweb.ui;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import static ets2painelweb.ui.WindowComponents.*;

/** A focusable, taskbar-free popup independent of the hidden main frame. */
final class TrayMenu extends JDialog {
    private final JPanel body = new JPanel();
    private final ArrayList<JButton> items = new ArrayList<>();

    TrayMenu(String state, String address, boolean online) {
        super((Frame) null);
        setUndecorated(true);
        setType(Type.POPUP);
        setAlwaysOnTop(true);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(borderColor()),
                BorderFactory.createEmptyBorder(8, 8, 8, 8)));
        setContentPane(body);
        var status = label(state, 13, true);
        status.setIcon(DashboardIcon.DOT);
        status.setForeground(online ? successColor() : warningColor());
        var header = new JPanel(new GridLayout(0, 1, 0, 4));
        header.setBackground(UIManager.getColor("TextField.background"));
        header.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        header.add(label("ETS2 Dashboard Web", 15, true));
        header.add(status);
        if (!address.isBlank()) header.add(label(address, 14, false));
        body.add(header);
        body.add(Box.createVerticalStrut(5));
        addWindowFocusListener(new WindowAdapter() {
            @Override public void windowLostFocus(WindowEvent e) { dispose(); }
        });
        bind("ESCAPE", this::dispose);
        bind("UP", () -> moveFocus(-1));
        bind("DOWN", () -> moveFocus(1));
        bind("ENTER", () -> {
            if (getFocusOwner() instanceof JButton button) button.doClick(0);
        });
    }

    private void bind(String key, Runnable action) {
        body.registerKeyboardAction(e -> action.run(), KeyStroke.getKeyStroke(key), JComponent.WHEN_IN_FOCUSED_WINDOW);
    }

    private void moveFocus(int step) {
        int i = items.indexOf(getFocusOwner());
        items.get(Math.floorMod(i + step, items.size())).requestFocusInWindow();
    }

    void separator() {
        var line = new JSeparator();
        line.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        body.add(Box.createVerticalStrut(5));
        body.add(line);
        body.add(Box.createVerticalStrut(5));
    }

    void action(String title, DashboardIcon icon, boolean enabled, Runnable callback) {
        var button = new JButton(title, icon);
        button.putClientProperty("JButton.buttonType", "toolBarButton");
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setIconTextGap(10);
        button.setMargin(new Insets(7, 12, 7, 14));
        button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        button.setAlignmentX(Component.CENTER_ALIGNMENT);
        button.setEnabled(enabled);
        button.addActionListener(e -> { dispose(); callback.run(); });
        if (enabled) items.add(button);
        body.add(button);
    }

    void display() {
        var pointer = MouseInfo.getPointerInfo();
        if (pointer == null) return;
        var screen = pointer.getDevice().getDefaultConfiguration();
        var area = screen.getBounds();
        var insets = Toolkit.getDefaultToolkit().getScreenInsets(screen);
        var p = pointer.getLocation();
        pack();
        int right = area.x + area.width - insets.right;
        int bottom = area.y + area.height - insets.bottom;
        int top = area.y + insets.top;
        if (getHeight() > bottom - top) {
            setContentPane(new JScrollPane(body));
            setSize(getWidth() + 28, bottom - top);
        }
        setLocation(Math.max(area.x + insets.left, Math.min(p.x, right - getWidth())),
                Math.max(top, Math.min(p.y - getHeight(), bottom - getHeight())));
        setVisible(true);
        items.getFirst().requestFocusInWindow();
    }
}
