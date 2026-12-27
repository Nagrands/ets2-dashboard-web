package ets2painelweb.ui;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.event.*;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import static ets2painelweb.Language.tr;
import static ets2painelweb.ui.WindowComponents.*;

final class LogPanel {
    private final EventLog log;
    private String query = "";
    private EventLog.Level filter;
    private LogTable table;
    private boolean oldestFirst;
    private JLabel order;
    private final Map<EventLog.Level, JToggleButton> filters = new LinkedHashMap<>();
    private JLabel count, empty;
    private JScrollPane scroll;
    private JButton copy, export, clear;
    private List<EventLog.Entry> visible = List.of();

    LogPanel(EventLog log) { this.log = log; }

    JPanel build(Consumer<String> clipboard, Runnable openFolder) {
        JLabel subtitle = hint(tr("До %d событий за сеанс", "Up to %d events per session").formatted(EventLog.LIMIT));
        JPanel panel = new JPanel(new BorderLayout()) {
            @Override public void doLayout() {
                boolean compact = getHeight() < 500;
                subtitle.setVisible(!compact);
                ((BorderLayout) getLayout()).setVgap(compact ? 7 : 14);
                super.doLayout();
            }

            @Override public Insets getInsets() {
                return getHeight() < 500 ? new Insets(8, 12, 8, 12) : new Insets(18, 22, 18, 22);
            }
        };
        JPanel header = new JPanel(new BorderLayout(12, 8));
        JPanel title = new JPanel(new BorderLayout(0, 4));
        title.add(label(tr("Журнал", "Logs"), 28, true));
        title.add(subtitle, BorderLayout.SOUTH);
        header.add(title, BorderLayout.WEST);
        count = label("", 13, true);
        count.setOpaque(true);
        count.setForeground(mutedColor());
        count.setBackground(ThemeManager.isDark() ? new Color(0x182530) : new Color(0xeaf0f6));
        count.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(borderColor(), 1, true),
                new EmptyBorder(7, 16, 7, 16)));
        JPanel summary = new JPanel(new GridBagLayout());
        summary.add(count);
        header.add(summary, BorderLayout.EAST);
        JPanel controls = new JPanel(new BorderLayout(8, 10));
        JTextField search = new JTextField(query);
        search.setPreferredSize(new Dimension(200, 36));
        String prompt = tr("Поиск по событиям…", "Search events…");
        search.putClientProperty("JTextField.leadingIcon", DashboardIcon.SEARCH);
        search.putClientProperty("JTextField.placeholderText", prompt);
        search.getAccessibleContext().setAccessibleName(prompt);
        search.putClientProperty("JTextField.showClearButton", true);
        search.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { changedUpdate(e); }
            public void removeUpdate(DocumentEvent e) { changedUpdate(e); }
            public void changedUpdate(DocumentEvent e) {
                query = search.getText();
                refresh(true);
            }
        });
        controls.add(search, BorderLayout.NORTH);
        filters.clear();
        addFilter(null);
        addFilter(EventLog.Level.SUCCESS);
        addFilter(EventLog.Level.INFO);
        addFilter(EventLog.Level.WARNING);
        addFilter(EventLog.Level.ERROR);
        order = hint("");
        controls.add(actionLine(order, true, filters.values().toArray(JToggleButton[]::new)), BorderLayout.SOUTH);
        header.add(controls, BorderLayout.SOUTH);
        panel.add(header, BorderLayout.NORTH);

        table = new LogTable();
        table.getTableHeader().addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e) && table.columnAtPoint(e.getPoint()) == 0) {
                    oldestFirst = !oldestFirst;
                    refresh(true);
                }
            }
        });
        empty = new JLabel("", SwingConstants.CENTER);
        scroll = new JScrollPane(table);
        panel.add(scroll);
        copy = primaryButton(tr("Копировать", "Copy"), () -> clipboard.accept(text(table.forCopy())));
        table.getInputMap().put(KeyStroke.getKeyStroke("control C"), "copyEvents");
        table.getActionMap().put("copyEvents", new AbstractAction() {
            public void actionPerformed(ActionEvent e) { copy.doClick(0); }
        });
        export = button(tr("Экспорт…", "Export…"), this::export);
        clear = button(tr("Очистить всё…", "Clear all…"), this::confirmClear);
        clear.setForeground(LogTable.ink(EventLog.Level.ERROR));
        JButton folder = button(tr("Папка приложения", "App folder"), openFolder);
        folder.setIcon(DashboardIcon.FOLDER);
        copy.setIcon(DashboardIcon.COPY);
        export.setIcon(DashboardIcon.OPEN);
        for (var action : List.of(copy, export, folder, clear)) action.setMargin(new Insets(6, 8, 6, 8));
        panel.add(actionLine(clear, false, copy, export, folder), BorderLayout.SOUTH);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) updateActions();
        });
        refresh(true);
        return panel;
    }

    // FlowLayout wraps controls without increasing its preferred height. Reserve a
    // second row when large fonts leave too little room for the entire toolbar.
    private static JPanel actionLine(JComponent trailing, boolean optional, AbstractButton... buttons) {
        return new JPanel(null) {
            {
                for (Component button : buttons) add(button);
                add(trailing);
            }

            private int arrange(int width, boolean layout) {
                int gap = 6;
                int height = trailing.getPreferredSize().height;
                int needed = 0;
                for (Component c : buttons) {
                    height = Math.max(height, c.getPreferredSize().height);
                    needed += c.getPreferredSize().width + gap;
                }
                int tail = trailing.getPreferredSize().width;
                boolean show = !optional || needed + tail <= width;
                int x = 0, y = 0;
                for (Component c : getComponents()) {
                    if (c == trailing && !show) break;
                    int w = c.getPreferredSize().width;
                    if (x > 0 && x + w > width) {
                        y += height + gap;
                        x = 0;
                    }
                    if (layout) c.setBounds(c == trailing ? width - w : x, y, w, height);
                    x += w + gap;
                }
                if (layout) trailing.setVisible(show);
                return y + height;
            }

            @Override public Dimension getPreferredSize() {
                int width = getWidth();
                return new Dimension(0, arrange(width > 0 ? width : Integer.MAX_VALUE, false));
            }

            @Override public void doLayout() { arrange(getWidth(), true); }

            @Override public void setBounds(int x, int y, int width, int height) {
                boolean resized = getWidth() != width;
                super.setBounds(x, y, width, height);
                if (resized) revalidate();
            }
        };
    }

    private static JLabel hint(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(mutedColor());
        return label;
    }

    private void addFilter(EventLog.Level level) {
        var chip = new JToggleButton();
        chip.setMargin(new Insets(6, 3, 6, 3));
        if (ThemeManager.isDark()) chip.setBackground(new Color(0x14212b));
        chip.setForeground(level == null ? successColor() : LogTable.ink(level));
        chip.addActionListener(e -> {
            filter = level;
            refresh(true);
        });
        filters.put(level, chip);
    }

    private void updateActions() {
        int selected = table.getSelectedRowCount();
        count.setText(tr("Показано %d из %d", "Showing %d of %d").formatted(visible.size(), log.size())
                + (selected == 0 ? "" : tr(" · Выбрано ", " · Selected ") + selected));
        copy.setText(selected > 0 ? tr("Копировать выбранные", "Copy selected")
                : visible.size() == log.size() ? tr("Копировать все", "Copy all") : tr("Копировать видимые", "Copy visible"));
        export.setText(visible.isEmpty() ? tr("Экспорт…", "Export…") : tr("Экспорт TXT", "Export TXT") + " · " + visible.size());
    }

    void refresh() { refresh(false); }

    private void refresh(boolean reset) {
        var matches = log.matching(null, query);
        filters.forEach((level, chip) -> {
            long n = level == null ? matches.size() : matches.stream().filter(e -> e.level() == level).count();
            chip.setText("● " + (level == null ? tr("Все", "All") : level) + "  " + n);
            chip.setSelected(level == filter);
        });
        visible = filter == null ? matches : matches.stream().filter(e -> e.level() == filter).toList();
        if (oldestFirst) visible = visible.reversed();
        order.setText(oldestFirst ? tr("Сначала старые", "Oldest first") : tr("Сначала новые", "Newest first"));
        table.updateRows(visible, oldestFirst, reset);
        empty.setText(log.size() == 0 ? tr("Пока нет событий", "No events yet")
                : tr("Нет совпадений. Измените запрос или фильтр.", "No matches. Change the search or filter."));
        Component content = visible.isEmpty() ? empty : table;
        if (scroll.getViewport().getView() != content) scroll.setViewportView(content);
        updateActions();
        copy.setEnabled(!visible.isEmpty());
        export.setEnabled(!visible.isEmpty());
        clear.setEnabled(log.size() > 0);
    }

    private static String text(List<EventLog.Entry> entries) {
        return entries.stream().map(EventLog.Entry::toString).collect(Collectors.joining(System.lineSeparator()));
    }

    private void confirmClear() {
        String cancel = tr("Отмена", "Cancel");
        String confirm = tr("Очистить всё", "Clear all");
        clearIfConfirmed(message -> JOptionPane.showOptionDialog(scroll, message,
                tr("Очистить журнал?", "Clear log?"), JOptionPane.DEFAULT_OPTION,
                JOptionPane.WARNING_MESSAGE, null, new Object[]{cancel, confirm}, cancel) == 1);
    }

    void clearIfConfirmed(Predicate<String> confirm) {
        String message = tr("Всего событий: %d. Скрыто поиском и фильтром: %d.\n"
                        + "Все события сеанса будут удалены. Файл журнала сохранится.",
                "Total events: %d. Hidden by search and filter: %d.\n"
                        + "All session events will be removed. The log file will be kept.")
                .formatted(log.size(), log.size() - visible.size());
        if (confirm.test(message)) log.clear();
    }

    String exportText() { return text(visible); }

    static void writeExport(Path file, String snapshot) throws IOException {
        Files.writeString(file, snapshot);
    }

    private void export() {
        String snapshot = exportText();
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new java.io.File("dashboard-events.txt"));
        if (chooser.showSaveDialog(scroll) != JFileChooser.APPROVE_OPTION) return;
        Path file = chooser.getSelectedFile().toPath();
        try {
            if (Files.exists(file) && JOptionPane.showConfirmDialog(scroll, tr("Заменить файл?", "Replace file?"),
                    tr("Экспорт", "Export"), JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            writeExport(file, snapshot);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(scroll, tr("Не удалось сохранить журнал.\n", "Could not save log.\n") + e.getMessage(),
                    tr("Экспорт", "Export"), JOptionPane.ERROR_MESSAGE);
        }
    }
}
