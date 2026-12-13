package ets2painelweb.ui;

import ets2painelweb.keys.GameKeyPressService;
import ets2painelweb.keys.KeyActionWhitelist;
import ets2painelweb.keys.KeyActionWhitelist.Action;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static ets2painelweb.Language.tr;
import static ets2painelweb.ui.WindowComponents.*;

final class KeyEditor {
    private final GameKeyPressService service;
    private final Path file;
    private KeyActionWhitelist draft;
    private JPanel page, rows, toolbar;
    private boolean saving;
    private JLabel status;
    private JButton save, undo;

    KeyEditor(GameKeyPressService service, Path file) {
        this.service = service;
        this.file = file;
        draft = service.whitelist();
    }

    JPanel build() {
        page = page(tr("Управление", "Controls"), tr("Выберите клавишу, назначенную в игре. Используйте позиции раскладки US.",
                "Choose the key assigned in the game. Use US keyboard positions."));
        save = primaryButton(tr("Сохранить", "Save"), this::save);
        undo = button(tr("Отменить", "Revert"), () -> replace(service.whitelist()));
        toolbar = actions(save, undo, button(tr("Импорт", "Import"), () -> choose(false)),
                button(tr("Экспорт", "Export"), () -> choose(true)),
                button(tr("Сброс", "Reset"), () -> replace(KeyActionWhitelist.defaults())));
        addSection(page, toolbar);
        status = new JLabel(" ");
        addSection(page, status);
        rows = new JPanel(new GridLayout(0, 1, 0, 6));
        rows.setOpaque(false);
        rows.setAlignmentX(Component.LEFT_ALIGNMENT);
        page.add(rows);
        refresh();
        return page;
    }

    private boolean dirty() { return draft != service.whitelist(); }

    boolean canClose() {
        if (saving) return false;
        return !dirty() || JOptionPane.showConfirmDialog(page,
                tr("Закрыть без сохранения назначений?", "Close without saving key bindings?"),
                tr("Клавиши", "Keys"), JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }

    private void replace(KeyActionWhitelist next) {
        if (dirty() && JOptionPane.showConfirmDialog(page,
                tr("Отменить несохранённые изменения?", "Discard unsaved changes?"),
                tr("Клавиши", "Keys"), JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        draft = next;
        refresh();
    }

    private void refresh() {
        for (var action : toolbar.getComponents()) action.setEnabled(!saving);
        save.setEnabled(!saving && dirty());
        undo.setEnabled(!saving && dirty());
        status.setText(dirty() ? tr("Изменения вступят в силу после сохранения.", "Save to apply these changes.")
                : tr("Нажмите на клавишу, чтобы изменить назначение.", "Click a key to change its binding."));
        if (saving) status.setText(tr("Сохранение назначений…", "Saving bindings…"));
        status.setForeground(dirty() ? warningColor() : UIManager.getColor("Label.foreground"));
        rows.removeAll();
        var defaults = KeyActionWhitelist.defaults();
        for (Action action : draft.all().values()) {
            JPanel row = new JPanel(new BorderLayout(12, 0));
            row.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(borderColor(), 1, true),
                    BorderFactory.createEmptyBorder(5, 12, 5, 8)));
            row.setBackground(UIManager.getColor("TextField.background"));
            String title = defaults.find(action.name()).map(Action::description).orElse(action.name());
            JLabel label = new JLabel();
            label.putClientProperty("html.disable", true);
            label.setText(title);
            row.add(label, BorderLayout.CENTER);
            JButton binding = button("", () -> edit(action));
            binding.setEnabled(!saving);
            binding.putClientProperty("html.disable", true);
            binding.setText("%s   ·   0x%02X".formatted(action.key(), action.scancode()));
            binding.setPreferredSize(new Dimension(165, 30));
            row.add(binding, BorderLayout.EAST);
            rows.add(row);
        }
        rows.revalidate();
        rows.repaint();
    }

    private void edit(Action action) {
        JComboBox<KeyboardKey> choices = new JComboBox<>(KeyboardKey.KEYS.toArray(KeyboardKey[]::new));
        choices.setSelectedItem(KeyboardKey.KEYS.stream().filter(k -> k.scan() == action.scancode()).findFirst().orElse(null));
        JTextField capture = readOnlyField();
        capture.setText(tr("Нажмите клавишу здесь", "Press a key here"));
        capture.addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent event) {
                if (event.getKeyCode() == KeyEvent.VK_TAB || event.getKeyCode() == KeyEvent.VK_ESCAPE) return;
                event.consume();
                KeyboardKey key = KeyboardKey.from(event);
                choices.setSelectedItem(key);
                capture.setText(key == null ? tr("Выберите клавишу из списка", "Choose a key from the list") : key.name());
            }
        });
        String title = tr("Назначение клавиши", "Key binding") + " · " + action.name();
        SwingUtilities.invokeLater(capture::requestFocusInWindow);
        int result = JOptionPane.showConfirmDialog(page, new Object[]{capture, tr("Или выберите из списка", "Or choose from the list"), choices},
                title, JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result != JOptionPane.OK_OPTION || !(choices.getSelectedItem() instanceof KeyboardKey key)) return;
        if (key.scan() == action.scancode() && key.name().equals(action.key())) return;
        try {
            draft = draft.withKey(action.name(), key.scan(), key.name());
            refresh();
        } catch (IOException e) {
            error(e);
        }
    }

    private void save() {
        if (saving || !dirty()) return;
        var snapshot = draft;
        saving = true;
        refresh();
        new SwingWorker<Void, Void>() {
            @Override protected Void doInBackground() throws IOException {
                service.saveBindings(file, snapshot);
                return null;
            }

            @Override protected void done() {
                saving = false;
                refresh();
                try {
                    get();
                    status.setText(tr("Назначения сохранены и применены.", "Bindings saved and applied."));
                } catch (java.util.concurrent.ExecutionException e) {
                    error(new IOException(e.getCause().getMessage(), e.getCause()));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    error(new IOException(e));
                }
            }
        }.execute();
    }

    private void choose(boolean export) {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter("JSON", "json"));
        if (export) chooser.setSelectedFile(new java.io.File("keys-backup.json"));
        int result = export ? chooser.showSaveDialog(page) : chooser.showOpenDialog(page);
        if (result != JFileChooser.APPROVE_OPTION) return;
        Path path = chooser.getSelectedFile().toPath();
        try {
            if (!export) {
                replace(KeyActionWhitelist.read(path));
                return;
            }
            if (path.toAbsolutePath().normalize().equals(file.toAbsolutePath().normalize())
                    || (Files.exists(path) && Files.exists(file) && Files.isSameFile(path, file)))
                throw new IOException(tr("Выберите другой файл для экспорта.", "Select another file for export."));
            if (Files.exists(path) && JOptionPane.showConfirmDialog(page, tr("Заменить файл?", "Replace file?"),
                    tr("Экспорт", "Export"), JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            draft.write(path);
        } catch (IOException e) {
            error(e);
        }
    }

    private void error(IOException error) {
        JTextArea message = new JTextArea(error.getMessage(), 4, 36);
        message.setEditable(false);
        message.setLineWrap(true);
        JOptionPane.showMessageDialog(page, new JScrollPane(message),
                tr("Ошибка настройки клавиш", "Key binding error"), JOptionPane.ERROR_MESSAGE);
    }
}
