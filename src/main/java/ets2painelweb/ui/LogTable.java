package ets2painelweb.ui;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.AbstractTableModel;
import java.awt.*;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import static ets2painelweb.Language.tr;
import static ets2painelweb.ui.WindowComponents.*;

final class LogTable extends JTable {
    private List<EventLog.Entry> rows = List.of();
    private final Map<EventLog.Entry, Integer> heights = new IdentityHashMap<>();
    private final JTextArea message = new JTextArea();
    private final JLabel time = new JLabel();
    private final JLabel badge = new JLabel();
    private final JPanel levelCell = new JPanel(new GridBagLayout());
    private int measuredWidth;
    private boolean oldestFirst;
    private boolean followOnLayout;

    private final AbstractTableModel events = new AbstractTableModel() {
        public int getRowCount() { return rows.size(); }
        public int getColumnCount() { return 3; }
        public Object getValueAt(int row, int column) {
            var entry = rows.get(row);
            return switch (column) {
                case 0 -> entry.time();
                case 1 -> entry.level();
                default -> entry.message().get();
            };
        }
    };

    LogTable() {
        setModel(events);
        setShowVerticalLines(false);
        setGridColor(borderColor());
        setShowHorizontalLines(true);
        if (ThemeManager.isDark()) {
            setBackground(new Color(0x14202b));
            setForeground(new Color(0xe4edf2));
            setSelectionBackground(new Color(0x1b4a47));
            setSelectionForeground(Color.WHITE);
        }
        JLabel heading = new JLabel();
        heading.setFont(getFont().deriveFont(Font.BOLD));
        heading.setOpaque(true);
        heading.setForeground(mutedColor());
        heading.setBackground(ThemeManager.isDark() ? new Color(0x192a36) : new Color(0xeaf0f6));
        getTableHeader().setDefaultRenderer((table, value, selected, focus, row, column) -> {
            heading.setText(value.toString());
            heading.setHorizontalTextPosition(SwingConstants.LEFT);
            heading.setIcon(column == 0 ? (oldestFirst ? DashboardIcon.UP : DashboardIcon.DOWN) : null);
            heading.setBorder(new EmptyBorder(0, column == 0 ? 14 : 8, 0, 0));
            return heading;
        });
        setRowHeight(43);
        getTableHeader().setReorderingAllowed(false);
        getTableHeader().setPreferredSize(new Dimension(0, 32));
        time.setFont(new Font(Font.MONOSPACED, Font.PLAIN, getFont().getSize()));
        time.setOpaque(true);
        badge.setOpaque(true);
        badge.setFont(ThemeManager.font(true, 14));
        GridBagConstraints left = new GridBagConstraints();
        left.anchor = GridBagConstraints.WEST;
        left.weightx = 1;
        left.insets.left = 8;
        levelCell.add(badge, left);
        message.setFont(getFont());
        message.setLineWrap(true);
        message.setWrapStyleWord(true);
        message.setBorder(new EmptyBorder(7, 8, 7, 10));
        fixed(0, Math.max(100, time.getFontMetrics(time.getFont()).stringWidth("00:00:00") + 30));
        int width = 110;
        for (var level : EventLog.Level.values())
            width = Math.max(width, badge.getFontMetrics(badge.getFont()).stringWidth("●  " + level) + 40);
        fixed(1, width);
        getColumnModel().getColumn(1).setHeaderValue(tr("Уровень", "Level"));
        getColumnModel().getColumn(2).setHeaderValue(tr("Сообщение", "Message"));
        setDefaultRenderer(Object.class, (table, value, selected, focus, row, column) ->
                render(row, column, value, selected));
    }

    private void fixed(int column, int width) {
        var c = getColumnModel().getColumn(column);
        c.setMinWidth(width);
        c.setMaxWidth(width);
        c.setResizable(false);
    }

    static Color ink(EventLog.Level level) {
        return switch (level) {
            case SUCCESS -> successColor();
            case WARNING -> warningColor();
            case ERROR -> ThemeManager.isDark() ? new Color(0xff9a9a) : new Color(0xae2030);
            case INFO -> ThemeManager.isDark() ? new Color(0xa6c8e3) : new Color(0x285e89);
        };
    }

    static Color tint(Color base, Color accent, int weight) {
        return new Color((base.getRed() * (10 - weight) + accent.getRed() * weight) / 10,
                (base.getGreen() * (10 - weight) + accent.getGreen() * weight) / 10,
                (base.getBlue() * (10 - weight) + accent.getBlue() * weight) / 10);
    }

    private Component render(int row, int column, Object value, boolean selected) {
        var level = rows.get(row).level();
        Color color = ink(level);
        boolean alert = level == EventLog.Level.WARNING || level == EventLog.Level.ERROR;
        Color bg = row % 2 == 0 ? getBackground() : tint(getBackground(), UIManager.getColor("Panel.background"), 4);
        if (alert) bg = tint(getBackground(), color, 1);
        if (selected) bg = getSelectionBackground();
        if (column == 1) {
            badge.setText(value.toString());
            badge.setIcon(switch (level) {
                case INFO -> DashboardIcon.INFO;
                case SUCCESS -> DashboardIcon.CHECK;
                case ERROR -> DashboardIcon.ERROR;
                case WARNING -> DashboardIcon.WARNING;
            });
            badge.setForeground(color);
            badge.setBackground(tint(getBackground(), color, 1));
            badge.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(tint(getBackground(), color, 4), 1, true),
                    new EmptyBorder(2, 7, 2, 7)));
            levelCell.setBackground(bg);
            return levelCell;
        }
        if (column == 0) {
            time.setText(value.toString());
            time.setForeground(selected ? getSelectionForeground() : mutedColor());
            time.setBackground(bg);
            time.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 4, 0, 0, alert ? color : bg),
                    new EmptyBorder(0, 10, 0, 0)));
            return time;
        }
        message.setBackground(bg);
        message.setForeground(selected ? getSelectionForeground() : getForeground());
        message.setText(value.toString());
        return message;
    }

    List<EventLog.Entry> forCopy() {
        return getSelectedRowCount() == 0 ? rows
                : java.util.Arrays.stream(getSelectedRows()).mapToObj(rows::get).toList();
    }

    void updateRows(List<EventLog.Entry> next, boolean ascending, boolean reset) {
        // Distinct events can have identical timestamps, levels and message suppliers.
        var selected = Collections.newSetFromMap(new IdentityHashMap<EventLog.Entry, Boolean>());
        for (int index : getSelectedRows()) selected.add(rows.get(index));
        Rectangle view = getVisibleRect();
        int top = rowAtPoint(view.getLocation());
        int offset = top < 0 ? 0 : view.y - getCellRect(top, 0, true).y;
        boolean follow = reset || rows.isEmpty() || top < 0 ||
                (oldestFirst ? view.y + view.height >= getPreferredSize().height : view.y == 0);
        EventLog.Entry anchor = follow ? null : rows.get(top);
        oldestFirst = ascending;
        getColumnModel().getColumn(0).setHeaderValue(tr("Время", "Time"));
        getTableHeader().repaint();
        rows = next;
        events.fireTableDataChanged();
        var retained = new IdentityHashMap<EventLog.Entry, Integer>();
        int target = ascending ? 0 : Math.max(0, rows.size() - 1);
        for (int i = 0; i < rows.size(); i++) {
            var item = rows.get(i);
            if (item == anchor) target = i;
            if (selected.contains(item)) addRowSelectionInterval(i, i);
            if (heights.containsKey(item)) retained.put(item, heights.get(item));
        }
        heights.clear();
        heights.putAll(retained);
        measure();
        followOnLayout = follow && ascending;
        if (getParent() instanceof JViewport viewport) {
            int end = Math.max(0, getPreferredSize().height - viewport.getExtentSize().height);
            int y = follow ? (ascending ? end : 0) : getCellRect(target, 0, true).y + offset;
            viewport.setViewPosition(new Point(0, Math.min(end, y)));
        }
    }

    @Override public void doLayout() {
        super.doLayout();
        measure();
        if (followOnLayout && getParent() instanceof JViewport viewport && viewport.getHeight() > 0) {
            followOnLayout = false;
            viewport.setViewPosition(new Point(0, Math.max(0, getPreferredSize().height - viewport.getHeight())));
        }
    }

    private void measure() {
        int width = getColumnModel().getColumn(2).getWidth() - getColumnModel().getColumnMargin();
        if (width <= 30 || getWidth() == 0) return;
        if (width != measuredWidth) {
            measuredWidth = width;
            heights.clear();
        }
        for (int i = 0; i < rows.size(); i++) {
            int height = heights.computeIfAbsent(rows.get(i), entry -> {
                message.setText(entry.message().get());
                message.setSize(width, Short.MAX_VALUE);
                return Math.max(getRowHeight(), message.getPreferredSize().height + getRowMargin());
            });
            if (getRowHeight(i) != height) setRowHeight(i, height);
        }
    }

}
