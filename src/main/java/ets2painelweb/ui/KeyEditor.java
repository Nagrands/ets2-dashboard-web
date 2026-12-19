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
    private JPanel page, rows, toolbar, extra;
    private boolean saving;
    private final java.util.function.BooleanSupplier confirmReset;
    private JLabel status;
    private JButton save, undo;

    KeyEditor(GameKeyPressService service, Path file) {
        this(service,file,null);
    }

    KeyEditor(GameKeyPressService service, Path file, java.util.function.BooleanSupplier confirmReset) {
        this.confirmReset = confirmReset != null ? confirmReset : () -> JOptionPane.showConfirmDialog(page,
                tr("Заменить все команды заводскими?", "Replace all commands with defaults?"),
                tr("Сброс","Reset"),JOptionPane.YES_NO_OPTION)==JOptionPane.YES_OPTION;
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
                button(tr("Сброс", "Reset"), () -> {
                    if (confirmReset.getAsBoolean()) {
                        draft = KeyActionWhitelist.defaults(); refresh();
                    }
                }));
        addSection(page, toolbar);
        extra = actions(button(tr("+ Добавить","+ Add"), () -> edit(null)),
                button(tr("Восстановить…","Restore…"),this::restore),
                button(tr("Вернуть недостающие","Restore missing"),() -> {
                    draft = draft.merge(KeyActionWhitelist.defaults(),false); refresh();
                }));
        addSection(page,extra);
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
        for (var c : extra.getComponents()) c.setEnabled(!saving);
        save.setEnabled(!saving && dirty());
        undo.setEnabled(!saving && dirty());
        status.setText(dirty() ? tr("Изменения вступят в силу после сохранения.", "Save to apply these changes.")
                : tr("Нажмите на клавишу, чтобы изменить назначение.", "Click a key to change its binding."));
        if (saving) status.setText(tr("Сохранение назначений…", "Saving bindings…"));
        status.setForeground(dirty() ? warningColor() : UIManager.getColor("Label.foreground"));
        rows.removeAll();

        for (Action action : draft.all().values()) {
            JPanel row = new JPanel(new BorderLayout(12, 0));
            row.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(borderColor(), 1, true),
                    BorderFactory.createEmptyBorder(5, 12, 5, 8)));
            row.setBackground(UIManager.getColor("TextField.background"));
            String title = action.icon()+" "+title(action)+(action.visible()?"":tr(" (скрыто)"," (hidden)"));
            var duplicates = draft.all().values().stream().filter(a -> a!=action && a.codes().equals(action.codes()))
                    .map(this::title).toList();
            JLabel label = new JLabel();
            label.putClientProperty("html.disable", true);
            label.setText((duplicates.isEmpty()?"":"⚠ ")+title);
            if (!duplicates.isEmpty()) {
                label.setForeground(warningColor());
                label.setToolTipText(tr("Также назначено: ","Also assigned: ")+String.join(", ",duplicates));
            }
            row.add(label, BorderLayout.CENTER);
            JButton binding = button("", () -> edit(action));
            binding.setEnabled(!saving);
            binding.putClientProperty("html.disable", true);
            binding.setText(action.binding());
            binding.setPreferredSize(new Dimension(165, 30));
            var tools = actions(binding,button("↑",()->move(action,-1)),button("↓",()->move(action,1)),
                    button("×",()->update(draft.all().values().stream().filter(a -> a!=action).toList())));
            for (var c : tools.getComponents()) c.setEnabled(!saving);
            row.add(tools, BorderLayout.EAST);
            rows.add(row);
        }
        rows.revalidate();
        rows.repaint();
    }

    private void update(java.util.List<Action> list) {
        draft = draft.ordered(list);
        refresh();
    }

    private void move(Action a, int delta) {
        var list = new java.util.ArrayList<>(draft.all().values());
        int i = list.indexOf(a);
        if (i+delta < 0 || i+delta >= list.size()) return;
        java.util.Collections.swap(list,i,i+delta);
        update(list);
    }

    private void restore() {
        var defaults = KeyActionWhitelist.defaults();
        var missing = defaults.all().values().stream().filter(a -> draft.find(a.name()).isEmpty()).toList();
        if (missing.isEmpty()) {
            JOptionPane.showMessageDialog(page,tr("Все стандартные команды уже есть","All defaults are present"));
            return;
        }
        var list = new JList<>(missing.stream().map(Action::description).toArray(String[]::new));
        list.setSelectionInterval(0,missing.size()-1);
        if (JOptionPane.showConfirmDialog(page,new JScrollPane(list),tr("Вернуть выбранные","Restore selected"),
                JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        var entries = new java.util.ArrayList<>(draft.all().values());
        for (int i : list.getSelectedIndices()) entries.add(missing.get(i));
        update(entries);
    }

    private String title(Action a) {
        if (!a.title().isBlank()) return a.title();
        return KeyActionWhitelist.defaults().find(a.name()).map(Action::description)
                .orElse(a.description().isBlank() ? a.name() : a.description());
    }

    private void edit(Action action) {
        boolean create = action == null;
        Action a = create ? new Action("custom-"+java.util.UUID.randomUUID(),30,"A","") : action;
        var name = new JTextField(create ? "" : title(a),24);
        var icons = new JComboBox<>(KeyActionWhitelist.ICONS.toArray(String[]::new));
        icons.insertItemAt(tr("Авто","Auto"),0);
        icons.setSelectedIndex(KeyActionWhitelist.ICONS.indexOf(a.icon())+1);
        var choices = new JComboBox<>(KeyboardKey.KEYS.toArray(KeyboardKey[]::new));
        choices.setSelectedItem(KeyboardKey.KEYS.stream().filter(k -> k.scan()==a.scancode()).findFirst().orElse(null));
        var ctrl = new JCheckBox("Ctrl",(a.modifiers()&1)!=0);
        var shift = new JCheckBox("Shift",(a.modifiers()&2)!=0);
        var alt = new JCheckBox("Alt",(a.modifiers()&4)!=0);
        JPanel mods = new JPanel();
        mods.add(ctrl); mods.add(shift); mods.add(alt);
        var mode = new JComboBox<>(new String[]{tr("Нажатие","Press"),tr("Удержание","Hold"),
                tr("Таймер","Timer"),tr("Переключатель","Toggle")});
        mode.setSelectedIndex(a.mode().ordinal());
        var ms = new JSpinner(new SpinnerNumberModel(a.duration(),1,3600000,100));
        var duration = new JPanel();
        duration.add(ms); duration.add(new JLabel(tr("мс","ms")));
        duration.setVisible(mode.getSelectedIndex()==2);
        mode.addActionListener(e -> {
            duration.setVisible(mode.getSelectedIndex()==2);
            Window w = SwingUtilities.getWindowAncestor(mode);
            if (w != null) w.pack();
        });
        var visible = new JCheckBox(tr("Отображать на панелях","Show on panels"),a.visible());
        JTextField capture = readOnlyField();
        capture.setText(tr("Нажмите сочетание здесь","Press shortcut here"));
        capture.addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent event) {
                int vk = event.getKeyCode();
                if (vk==KeyEvent.VK_TAB || vk==KeyEvent.VK_ESCAPE || vk==KeyEvent.VK_CONTROL ||
                        vk==KeyEvent.VK_SHIFT || vk==KeyEvent.VK_ALT) return;
                event.consume();
                var key = KeyboardKey.KEYS.stream().filter(k -> k.vk()==vk).findFirst().orElse(null);
                choices.setSelectedItem(key);
                ctrl.setSelected(event.isControlDown());
                shift.setSelected(event.isShiftDown());
                alt.setSelected(event.isAltDown());
                capture.setText(key == null ? tr("Выберите из списка","Choose from list") : key.name());
            }
        });
        Object[] form = {tr("Название","Name"),name,tr("Иконка","Icon"),icons,capture,choices,mods,
                tr("Режим","Mode"),mode,duration,visible};
        while (JOptionPane.showConfirmDialog(page,form,tr("Команда","Command"),JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE)==JOptionPane.OK_OPTION) {
            try { ms.commitEdit(); } catch (java.text.ParseException ex) {
                JOptionPane.showMessageDialog(page,tr("Проверьте время","Check duration")); continue;
            }
            if (name.getText().isBlank() || !(choices.getSelectedItem() instanceof KeyboardKey k)) {
                JOptionPane.showMessageDialog(page,tr("Укажите название и клавишу","Enter a name and a key")); continue;
            }
            String label = name.getText().strip();
            var next = new Action(a.name(),k.scan(),k.name(),create ? label : a.description(),
                    KeyActionWhitelist.Mode.values()[mode.getSelectedIndex()],(int)ms.getValue(),
                    (ctrl.isSelected()?1:0)+(shift.isSelected()?2:0)+(alt.isSelected()?4:0),visible.isSelected(),
                    icons.getSelectedIndex()==0 ? "" : (String)icons.getSelectedItem(),
                    !create && label.equals(title(a)) ? a.title() : label);
            var list = new java.util.ArrayList<>(draft.all().values());
            if (create) list.add(next); else list.set(list.indexOf(a),next);
            update(list);
            return;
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
                var incoming = KeyActionWhitelist.read(path);
                long added = incoming.all().keySet().stream().filter(id -> !draft.all().containsKey(id)).count();
                long same = incoming.all().values().stream().filter(a -> a.equals(draft.all().get(a.name()))).count();
                String summary = tr("Новых %d · Изменено %d · Совпадает %d","New %d · Changed %d · Unchanged %d")
                        .formatted(added,incoming.all().size()-added-same,same);
                String[] options = {tr("Заменить","Replace"),tr("Добавить недостающие","Add missing"),tr("Обновить и добавить","Update and add")};
                int choice = JOptionPane.showOptionDialog(page,summary,
                        tr("Импорт","Import"),JOptionPane.DEFAULT_OPTION,JOptionPane.QUESTION_MESSAGE,null,options,options[1]);
                if (choice==0) replace(incoming);
                if (choice>0) { draft = draft.merge(incoming,choice==2); refresh(); }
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
