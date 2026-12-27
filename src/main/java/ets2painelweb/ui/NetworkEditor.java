package ets2painelweb.ui;

import javax.swing.*;
import javax.swing.event.*;
import java.util.List;
import static ets2painelweb.Language.tr;
import static ets2painelweb.ui.WindowComponents.*;

final class NetworkEditor {
    final JComboBox<String> mode = new JComboBox<>(new String[]{
            tr("Все интерфейсы", "All interfaces"), tr("Конкретный IPv4", "Specific IPv4")});
    final JComboBox<String> ip = new JComboBox<>();
    final JTextField port = new JTextField();
    final JLabel message = new JLabel(" ");
    private final JLabel preview = new JLabel(" ");
    private final JComboBox<Ipv4NetworkInterface> adapters;
    private final JButton apply, cancel, refresh;
    private boolean busy;
    private String original = "";
    private Object initialAdapter;
    private final JLabel pending = label(" ", 13, true);

    NetworkEditor(JComboBox<Ipv4NetworkInterface> adapters, Runnable submit, Runnable reset, Runnable reload) {
        this.adapters = adapters;
        ip.setEditable(true);
        apply = primaryButton(tr("Применить", "Apply"), submit);
        cancel = button(tr("Отмена", "Cancel"), reset);
        refresh = button(tr("Обновить список", "Refresh list"), reload);
        mode.addActionListener(e -> update());
        adapters.addActionListener(e -> update());
        var listener = new DocumentListener() {
            public void changedUpdate(DocumentEvent e) { update(); }
            public void insertUpdate(DocumentEvent e) { update(); }
            public void removeUpdate(DocumentEvent e) { update(); }
        };
        port.getDocument().addDocumentListener(listener);
        ((JTextField) ip.getEditor().getEditorComponent()).getDocument().addDocumentListener(listener);
        message.setForeground(warningColor());
    }

    JPanel panel(boolean override) {
        preview.setOpaque(true);
        preview.setForeground(accent());
        preview.setBackground(new java.awt.Color(ThemeManager.isDark() ? 0x173731 : 0xd9f4ed));
        preview.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        pending.setForeground(warningColor());
        JPanel fields = new JPanel(new java.awt.GridLayout(1, 2, 10, 0));
        fields.add(stack(label(tr("Локальный IPv4", "Local IPv4"), 14, false), ip));
        fields.add(stack(label(override ? tr("TCP-порт · --porta=", "TCP port · --porta=")
                : tr("TCP-порт", "TCP port"), 14, false), port));
        message.setFont(ThemeManager.font(false, 13));
        message.setVisible(!message.getText().isBlank());
        message.addPropertyChangeListener("text", e -> message.setVisible(!message.getText().isBlank()));
        return card(tr("Подключение", "Connection"), mode,
                label(tr("Адаптер для ссылки", "Link adapter"), 14, false), adapters,
                fields, preview, label(tr("При смене адреса откройте новую ссылку на устройствах.",
                        "If the address changes, open the new link on your devices."), 13, false),
                pending, message, actions(apply, cancel, refresh));
    }

    void reset(String host, int tcp, List<Ipv4NetworkInterface> list) {
        mode.setSelectedIndex(host.isEmpty() ? 0 : 1);
        reload(list);
        ip.setSelectedItem(host.isEmpty() ? list.getFirst().ip() : host);
        port.setText(String.valueOf(tcp));
        initialAdapter = adapters.getSelectedItem();
        original = signature();
        message.setText(" ");
        update();
    }

    void reload(List<Ipv4NetworkInterface> list) {
        initialAdapter = adapters.getSelectedItem();
        String draft = input();
        ip.setModel(new DefaultComboBoxModel<>(list.stream().map(Ipv4NetworkInterface::ip).toArray(String[]::new)));
        ip.setSelectedItem(draft);
        update();
    }

    private String input() { return ip.getEditor().getItem().toString().strip(); }
    String host() { return mode.getSelectedIndex() == 0 ? "" : input(); }

    static int parsePort(String text) {
        if (!text.matches("[0-9]{1,5}")) return -1;
        int n = Integer.parseInt(text);
        return n > 0 && n <= 65535 ? n : -1;
    }

    void busy(boolean value) {
        busy = value;
        for (var c : List.of(mode, port, apply, cancel, refresh)) c.setEnabled(!busy);
        update();
    }

    private String signature() {
        return mode.getSelectedIndex() + ":" + (mode.getSelectedIndex() == 1 ? input() : "")
                + ":" + port.getText().strip();
    }

    void update() {
        boolean manual = mode.getSelectedIndex() == 1;
        boolean changed = !original.equals(signature()) || (!manual && !java.util.Objects.equals(initialAdapter, adapters.getSelectedItem()));
        pending.setText(changed ? tr("Есть несохранённые изменения", "Unsaved changes") : " ");
        pending.setVisible(changed);
        adapters.setEnabled(!busy && !manual);
        ip.setEnabled(!busy && manual);
        var selected = (Ipv4NetworkInterface) adapters.getSelectedItem();
        String address = manual ? input() : selected == null ? "" : selected.ip();
        preview.setText(tr("После применения", "After applying") + "   http://" + address + ":" + port.getText().strip() + "/");
    }
}
