package ets2painelweb.ui;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import static ets2painelweb.Language.tr;
import static ets2painelweb.ui.WindowComponents.*;

final class LogPanel {
    private final EventLog log;
    private String query = "";
    private EventLog.Level filter;
    private JList<EventLog.Entry> list;
    private JLabel count, empty;
    private JScrollPane scroll;
    private JButton copy, export, clear;
    private List<EventLog.Entry> visible = List.of();

    LogPanel(EventLog log) { this.log = log; }

    JPanel build(Consumer<String> clipboard, Runnable openFolder) {
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setBorder(new EmptyBorder(22, 24, 22, 24));
        JPanel header = new JPanel(new BorderLayout(12, 12));
        header.add(label(tr("Журнал", "Logs"), 26, true), BorderLayout.WEST);
        count = new JLabel();
        header.add(count, BorderLayout.EAST);
        JPanel controls = new JPanel(new BorderLayout(8, 0));
        JTextField search = new JTextField(query);
        JLabel caption = new JLabel(tr("Поиск", "Search"));
        caption.setLabelFor(search);
        search.putClientProperty("JTextField.showClearButton", true);
        search.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { changedUpdate(e); }
            public void removeUpdate(DocumentEvent e) { changedUpdate(e); }
            public void changedUpdate(DocumentEvent e) {
                query = search.getText();
                refresh();
            }
        });
        JComboBox<Object> levels = new JComboBox<>();
        levels.addItem(tr("Все события", "All events"));
        for (var level : EventLog.Level.values()) levels.addItem(level);
        if (filter != null) levels.setSelectedItem(filter);
        levels.addActionListener(e -> {
            filter = levels.getSelectedItem() instanceof EventLog.Level level ? level : null;
            refresh();
        });
        controls.add(caption, BorderLayout.WEST);
        controls.add(search, BorderLayout.CENTER);
        controls.add(levels, BorderLayout.EAST);
        header.add(controls, BorderLayout.SOUTH);
        panel.add(framed(header), BorderLayout.NORTH);

        list = new JList<>();
        list.setCellRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> source, Object value, int index,
                                                                    boolean selected, boolean focus) {
                super.getListCellRendererComponent(source, value, index, selected, focus);
                setBorder(new EmptyBorder(7, 10, 7, 10));
                if (!selected && value instanceof EventLog.Entry entry) {
                    setForeground(switch (entry.level()) {
                        case SUCCESS -> successColor();
                        case WARNING -> warningColor();
                        case ERROR -> ThemeManager.isDark() ? new Color(255, 142, 142) : new Color(175, 30, 43);
                        case INFO -> source.getForeground();
                    });
                }
                return this;
            }
        });
        empty = new JLabel("", SwingConstants.CENTER);
        scroll = new JScrollPane(list);
        panel.add(scroll, BorderLayout.CENTER);
        copy = button(tr("Копировать", "Copy"), () -> clipboard.accept(text()));
        export = button(tr("Экспорт…", "Export…"), this::export);
        clear = button(tr("Очистить всё…", "Clear all…"), this::confirmClear);
        panel.add(framed(actions(copy, export, clear, button(tr("Папка приложения", "App folder"), openFolder))), BorderLayout.SOUTH);
        refresh();
        return panel;
    }

    void refresh() {
        visible = log.matching(filter, query);
        var selected = list.getSelectedValue();
        list.setListData(visible.toArray(EventLog.Entry[]::new));
        if (selected != null && visible.contains(selected)) list.setSelectedValue(selected, false);
        empty.setText(log.size() == 0 ? tr("Пока нет событий", "No events yet")
                : tr("Нет совпадений. Измените запрос или фильтр.", "No matches. Change the search or filter."));
        Component content = visible.isEmpty() ? empty : list;
        if (scroll.getViewport().getView() != content) scroll.setViewportView(content);
        count.setText(tr("Показано: ", "Showing: ") + visible.size() + " / " + log.size());
        copy.setEnabled(!visible.isEmpty());
        export.setEnabled(!visible.isEmpty());
        clear.setEnabled(log.size() > 0);
    }

    private String text() {
        return visible.stream().map(EventLog.Entry::toString).collect(Collectors.joining(System.lineSeparator()));
    }

    private void confirmClear() {
        if (JOptionPane.showConfirmDialog(list,
                tr("Очистить все события окна, включая скрытые фильтром? Файл журнала сохранится.",
                        "Clear all window events, including hidden ones? The log file will be kept."),
                tr("Очистить журнал", "Clear log"), JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) log.clear();
    }

    private void export() {
        String snapshot = text();
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(new java.io.File("dashboard-events.txt"));
        if (chooser.showSaveDialog(list) != JFileChooser.APPROVE_OPTION) return;
        Path file = chooser.getSelectedFile().toPath();
        try {
            if (Files.exists(file) && JOptionPane.showConfirmDialog(list, tr("Заменить файл?", "Replace file?"),
                    tr("Экспорт", "Export"), JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            Files.writeString(file, snapshot);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(list, tr("Не удалось сохранить журнал.\n", "Could not save log.\n") + e.getMessage(),
                    tr("Экспорт", "Export"), JOptionPane.ERROR_MESSAGE);
        }
    }
}
