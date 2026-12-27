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
    private JPopupMenu menu;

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
        page = new JPanel();
        page.setLayout(new BoxLayout(page, BoxLayout.Y_AXIS));
        page.setBorder(BorderFactory.createEmptyBorder(12, 16, 8, 16));
        save = primaryButton(tr("Сохранить", "Save"), this::save);
        undo = button(tr("Отменить", "Revert"), () -> replace(service.whitelist()));
        menu = new JPopupMenu();
        menu.add(button(tr("Импорт", "Import"), () -> choose(false)));
        menu.add(button(tr("Экспорт", "Export"), () -> choose(true)));
        menu.addSeparator();
        menu.add(button(tr("Восстановить…","Restore…"), this::restore));
        menu.add(button(tr("Вернуть недостающие","Restore missing"), () -> {
            draft = draft.merge(KeyActionWhitelist.defaults(), false);
            refresh();
        }));
        menu.add(button(tr("Сброс", "Reset"), () -> {
            if (confirmReset.getAsBoolean()) {
                draft = KeyActionWhitelist.defaults();
                refresh();
            }
        }));
        for (Component component : menu.getComponents()) {
            if (component instanceof JButton b) {
                b.setHorizontalAlignment(SwingConstants.LEFT);
                b.addActionListener(e -> menu.setVisible(false));
            }
        }
        JButton more = button(tr("Ещё", "More"), () -> {});
        more.setComponentPopupMenu(menu);
        more.addActionListener(e -> menu.show(more, 0, more.getHeight()));
        extra = actions(button(tr("Добавить команду", "Add command"), () -> edit(null)), more);
        status = label(" ", 13, false);
        JPanel top = new JPanel(new BorderLayout());
        top.add(extra, BorderLayout.EAST);
        top.add(label(tr("Управление", "Controls"), 28, true));
        top.add(status, BorderLayout.SOUTH);
        addSection(page, top);
        rows = new JPanel(new GridLayout(0, 1)) {
            @Override public void doLayout() {
                boolean narrow = getWidth() < 680;
                for (Component row : getComponents()) {
                    JPanel line = (JPanel) row;
                    JPanel tools = (JPanel)((BorderLayout)line.getLayout()).getLayoutComponent(BorderLayout.EAST);
                    tools.getComponent(1).setVisible(!narrow);
                }
                super.doLayout();
            }
        };
        rows.setAlignmentX(Component.LEFT_ALIGNMENT);
        page.add(rows);
        page.add(Box.createVerticalStrut(12));
        toolbar = actions(undo, save);
        ((FlowLayout) toolbar.getLayout()).setAlignment(FlowLayout.TRAILING);
        addSection(page, toolbar);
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
        for (var item : menu.getComponents()) item.setEnabled(!saving);
        for (var c : extra.getComponents()) c.setEnabled(!saving);
        save.setEnabled(!saving && dirty());
        undo.setEnabled(!saving && dirty());
        status.setText(dirty() ? tr("Изменения вступят в силу после сохранения.", "Save to apply these changes.")
                : tr("Нажмите на клавишу для изменения. Используйте позиции раскладки US.", "Click a key to edit. Use US keyboard positions."));
        if (saving) status.setText(tr("Сохранение назначений…", "Saving bindings…"));
        status.setForeground(dirty() ? warningColor() : UIManager.getColor("Label.foreground"));
        rows.removeAll();
        JPanel header = new JPanel(new BorderLayout());
        header.add(label(tr("Команда", "Command") + " · " + draft.all().size(), 14, true));
        JPanel fields = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 0));
        fields.add(column(tr("Клавиши", "Keys"), 142));
        fields.add(column(tr("Режим", "Mode"), 128));
        fields.add(column(tr("Действия", "Actions"), 106));
        header.add(fields, BorderLayout.EAST);
        header.setBorder(BorderFactory.createEmptyBorder(5, 12, 0, 6));
        rows.add(header);

        for (Action action : draft.all().values()) {
            JPanel row = new JPanel(new BorderLayout(4, 0));
            row.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, borderColor()),
                    BorderFactory.createEmptyBorder(6, 10, 6, 6)));
            row.setBackground(UIManager.getColor("TextField.background"));
            String title = action.icon()+" "+title(action)+(action.visible()?"":tr(" (скрыто)"," (hidden)"));
            var duplicates = draft.all().values().stream().filter(a -> a!=action && a.codes().equals(action.codes()))
                    .map(this::title).toList();
            JLabel label = new JLabel();
            label.putClientProperty("html.disable", true);
            label.setText(title);
            if (!duplicates.isEmpty()) {
                label.setIcon(DashboardIcon.WARNING);
                label.setForeground(warningColor());
                label.setToolTipText(tr("Также назначено: ","Also assigned: ")+String.join(", ",duplicates));
            }
            row.add(label, BorderLayout.CENTER);
            JButton binding = button("", () -> edit(action));
            binding.setEnabled(!saving);
            binding.putClientProperty("html.disable", true);
            binding.setText(action.binding());
            binding.setPreferredSize(new Dimension(142, 30));
            binding.putClientProperty("JButton.buttonType", null);

            String mode = switch (action.mode()) {
                case PRESS -> tr("Нажатие","Press");
                case HOLD -> tr("Удержание","Hold");
                case TIMER -> tr("Таймер","Timer");
                case TOGGLE -> tr("Переключатель","Toggle");
            };
            binding.setToolTipText(action.binding() + " · " + mode);
            JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 0));
            tools.setOpaque(false);
            tools.add(binding);
            JLabel modeLabel = column(mode, 128);
            modeLabel.setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 0));
            tools.add(modeLabel);
            tools.add(tool(DashboardIcon.UP, tr("Выше", "Move up"), () -> move(action,-1)));
            tools.add(tool(DashboardIcon.DOWN, tr("Ниже", "Move down"), () -> move(action,1)));
            tools.add(tool(DashboardIcon.TRASH, tr("Удалить", "Delete"),
                    () -> update(draft.all().values().stream().filter(a -> a!=action).toList())));
            attachDrag(label, action);
            for (var c : tools.getComponents()) c.setEnabled(!saving);
            row.add(tools, BorderLayout.EAST);
            rows.add(row);
        }
        rows.revalidate();
        rows.repaint();
    }

    private JLabel column(String text, int width) {
        JLabel label = label(text, 14, false);
        label.setPreferredSize(new Dimension(width, 30));
        label.setForeground(mutedColor());
        return label;
    }

    private JButton tool(DashboardIcon icon, String hint, Runnable run) {
        JButton b = button("", run);
        b.setIcon(icon);
        b.setPreferredSize(new Dimension(30, 30));
        b.setMargin(new Insets(0,0,0,0));
        b.setToolTipText(hint);
        b.getAccessibleContext().setAccessibleName(hint);
        if (icon == DashboardIcon.TRASH) {
            b.setForeground(LogTable.ink(EventLog.Level.ERROR));
        }
        return b;
    }

    private void attachDrag(JLabel handle, Action action) {
        handle.setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
        if (handle.getToolTipText() == null) handle.setToolTipText(handle.getText());
        var listener = new java.awt.event.MouseAdapter() {
            private int target = -1;
            private Color original;
            private Component highlight;

            private void clear() {
                if (highlight != null) highlight.setBackground(original);
                highlight = null;
                target = -1;
            }

            @Override public void mouseDragged(java.awt.event.MouseEvent e) {
                clear();
                if (saving || !SwingUtilities.isLeftMouseButton(e) || !SwingUtilities.isDescendingFrom(handle, rows)) return;
                Point p = SwingUtilities.convertPoint(handle,e.getPoint(),rows);
                rows.scrollRectToVisible(new Rectangle(p.x, p.y - 15, 1, 30));
                Component row = rows.getComponentAt(p);
                if (row == null || rows.getComponentZOrder(row) < 1) return;
                target = rows.getComponentZOrder(row) - 1;
                highlight = row;
                original = row.getBackground();
                row.setBackground(UIManager.getColor("Table.selectionBackground"));
            }

            @Override public void mouseReleased(java.awt.event.MouseEvent e) {
                int index = target;
                clear();
                if (index >= 0 && !saving && rows.contains(SwingUtilities.convertPoint(handle,e.getPoint(),rows)))
                    reorder(action, index);
            }
        };
        handle.addMouseMotionListener(listener);
        handle.addMouseListener(listener);
    }

    private void update(java.util.List<Action> list) {
        draft = draft.ordered(list);
        refresh();
    }

    private void move(Action a, int delta) {
        reorder(a, new java.util.ArrayList<>(draft.all().values()).indexOf(a) + delta);
    }

    private void reorder(Action a, int index) {
        var list = new java.util.ArrayList<>(draft.all().values());
        if (saving || index < 0 || index >= list.size() || index == list.indexOf(a) || !list.remove(a)) return;
        list.add(index, a);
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
        String done = tr("Готово", "Done");
        while (JOptionPane.showOptionDialog(page, form, tr("Команда","Command"), JOptionPane.DEFAULT_OPTION,
                JOptionPane.PLAIN_MESSAGE, null, new Object[]{done, tr("Отмена", "Cancel")}, done) == 0) {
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
