package ets2painelweb.ui;

import ets2painelweb.config.PersistedSettings;
import ets2painelweb.web.MapControl;
import javax.swing.*;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;

import static ets2painelweb.Language.tr;
import static ets2painelweb.ui.WindowComponents.*;

final class MapsPanel {
    final JPanel page = page(tr("Карты","Maps"),tr("Route Advisor обновляет карту в фоне.",
            "Route Advisor updates the map in the background."));
    private final MapControl maps;
    private final PersistedSettings settings;
    private final JLabel state = label(" ",15,true);
    private final JLabel source = new JLabel(" ");
    private final JTextField path = readOnlyField();
    private final JTextArea details = new JTextArea(3,28);
    private final JScrollPane tags;
    private final JPanel dlc = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEADING, 6, 3));
    private final JLabel amount = label("", 14, true);
    private java.util.List<String> lastLoaded = java.util.List.of();
    private final JProgressBar progress = new JProgressBar(0,100);
    private final JButton rebuild, automatic;
    private MapControl.Snapshot previous;

    MapsPanel(MapControl maps, PersistedSettings settings, Consumer<File> open) {
        this.maps = maps;
        this.settings = settings;
        progress.setStringPainted(false);
        progress.setPreferredSize(new java.awt.Dimension(1, 8));
        JPanel heading = new JPanel(new java.awt.BorderLayout());
        heading.add(state);
        heading.add(amount, java.awt.BorderLayout.EAST);
        dlc.setOpaque(false);
        tags = new JScrollPane(dlc, JScrollPane.VERTICAL_SCROLLBAR_NEVER, JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        tags.setPreferredSize(new java.awt.Dimension(1, 54));
        tags.setBorder(null);
        tags.setVisible(false);
        tags.getHorizontalScrollBar().setUnitIncrement(32);
        state.setIcon(DashboardIcon.MAPS);
        details.setEditable(false);
        details.setBackground(new java.awt.Color(ThemeManager.isDark() ? 0x14202b : 0xffffff));
        details.setFont(state.getFont().deriveFont(java.awt.Font.PLAIN,14f));
        details.setLineWrap(true);
        details.setWrapStyleWord(true);
        rebuild = primaryButton(tr("Пересобрать карту","Rebuild map"),this::request);
        automatic = button(tr("Автоопределение","Detect automatically"),()->select(null));
        addSection(page,card(tr("Карта ETS2", "ETS2 map"),heading,progress,actions(rebuild,
                button(tr("Папка карты","Map folder"),()->{
                    var directory = maps.snapshot().folder();
                    open.accept((Files.isDirectory(directory) ? directory : directory.getParent().getParent()).toFile());
                }))));
        addSection(page,card(tr("Файлы игры","Game files"),source,path,actions(
                button(tr("Выбрать папку…","Choose folder…"),this::choose),automatic)));
        addSection(page,card(tr("Дополнения и диагностика","DLC and diagnostics"),tags,new JScrollPane(details),
                actions(button(tr("Открыть отчёт","Open report"),()->{
                    var report = maps.snapshot().folder().resolve("report.json");
                    if (Files.isRegularFile(report)) open.accept(report.toFile());
                    else JOptionPane.showMessageDialog(page,tr("Отчёт появится после подготовки карты.",
                            "The report will be available after map preparation."));
                }))));
        refresh();
    }

    private void choose() {
        var chooser = new JFileChooser();
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setDialogTitle("Euro Truck Simulator 2");
        if (chooser.showOpenDialog(page)!=JFileChooser.APPROVE_OPTION) return;
        Path folder = chooser.getSelectedFile().toPath();
        if (!Files.isRegularFile(folder.resolve("base_map.scs")) ||
                !Files.isRegularFile(folder.resolve("bin/win_x64/eurotrucks2.exe"))) {
            JOptionPane.showMessageDialog(page,tr("Выберите папку ETS2 с base_map.scs и bin.",
                    "Select the ETS2 folder containing base_map.scs and bin."));
            return;
        }
        select(folder.toString());
    }

    private void select(String folder) {
        if (settings.update(draft->draft.routeMapPath=folder)) request();
        else JOptionPane.showMessageDialog(page,tr("Не удалось сохранить папку.","Could not save the folder."));
    }

    private void request() {
        maps.rebuild(settings.ets2GamePath, settings.routeMapPath);
        previous = null;
        refresh();
    }

    void updateOverview(OverviewPanel overview) {
        overview.map.update(state.getText(), progress.getValue(), progress.isIndeterminate(),
                progress.getValue() > 0 || !progress.getString().isBlank() ? progress.getValue() + "%" : "");
    }

    void refresh() {
        var snapshot = maps.snapshot();
        if (snapshot.equals(previous)) return;
        previous = snapshot;
        boolean auto = settings.routeMapPath==null;
        automatic.setEnabled(!auto);
        source.setText(auto ? tr("Автоопределение","Automatic detection") : tr("Выбрано вручную","Selected manually"));
        String folder = !auto ? settings.routeMapPath : snapshot.game()==null ?
                tr("Папка не найдена","Folder not found") : snapshot.game().toString();
        path.setText(folder);
        path.setToolTipText(folder);
        path.setCaretPosition(0);
        var p = snapshot.progress();
        boolean busy = snapshot.queued() || snapshot.state().equals("updating");
        rebuild.setEnabled(!busy);
        String text = snapshot.queued() ? tr("Запрос принят","Request queued") : switch(snapshot.state()) {
            case "ready" -> tr("Карта готова","Map ready");
            case "waiting" -> tr("Новая карта готова. Ждём окончания рейса.","New map ready. Waiting for the trip to end.");
            case "partial" -> tr("Часть DLC недоступна","Some DLC is unavailable");
            case "unavailable" -> p.stage().equals("missing") ? tr("ETS2 не найдена","ETS2 not found") :
                    tr("Ошибка обновления","Update failed");
            default -> switch(p.stage()) {
                case "steam" -> tr("Ожидание Steam","Waiting for Steam");
                case "settling" -> tr("Ожидание окончания записи файлов","Waiting for file changes to settle");
                case "archives" -> tr("Чтение архивов","Reading archives");
                case "sectors" -> tr("Чтение секторов","Reading sectors");
                case "links" -> tr("Соединение дорог","Connecting roads");
                case "assets" -> tr("Чтение полос и развязок","Reading lanes and junctions");
                case "routing" -> tr("Проверка маршрута","Checking a route");
                case "output" -> tr("Сохранение карты","Saving map");
                case "validating" -> tr("Проверка карты","Validating map");
                default -> tr("Проверка файлов","Checking files");
            };
        };
        state.setText(text);
        state.setForeground(busy ? LogTable.ink(EventLog.Level.INFO) : switch (snapshot.state()) {
            case "ready" -> successColor();
            case "waiting" -> warningColor();
            case "partial" -> new java.awt.Color(ThemeManager.isDark() ? 0xffaa66 : 0x984000);
            case "unavailable" -> LogTable.ink(EventLog.Level.ERROR);
            default -> page.getForeground();
        });
        progress.setForeground(state.getForeground());
        boolean sectors = busy && p.total()>0;
        int percent = sectors ? (int)(100L*p.processed()/p.total()) : 0;
        progress.setIndeterminate(busy && !sectors);
        progress.setValue(sectors ? percent : (snapshot.state().equals("ready") || snapshot.state().equals("waiting")) ? 100 : 0);
        progress.setString(sectors ? percent+"%   ·   "+p.processed()+" / "+p.total() : "");
        String info = tr("Загружено DLC · ","DLC loaded · ")+snapshot.loaded().size();
        amount.setText(sectors ? progress.getString() : !busy && progress.getValue() == 100 ? "100%" : "");
        if (!lastLoaded.equals(snapshot.loaded())) {
            lastLoaded = java.util.List.copyOf(snapshot.loaded());
            tags.setVisible(!lastLoaded.isEmpty());
            dlc.removeAll();
            for (String name : lastLoaded) {
                JLabel tag = label("", 14, false);
                tag.putClientProperty("html.disable", true);
                tag.setText(name);
                tag.setIcon(DashboardIcon.CHECK);
                tag.setForeground(successColor());
                tag.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(borderColor(), 1, true),
                        BorderFactory.createEmptyBorder(5, 9, 5, 9)));
                dlc.add(tag);
            }
            dlc.revalidate();
            dlc.repaint();
        }
        if (!snapshot.failed().isEmpty()) info+="\n"+tr("Ошибка чтения · ","Read error · ")+String.join(", ",snapshot.failed());
        if (!snapshot.reason().isBlank()) info+="\n"+snapshot.reason();
        if (snapshot.state().equals("partial") || snapshot.state().equals("unavailable"))
            info+="\n"+tr("Проверьте папку игры и доступ на запись. Сервер повторит попытку.",
                    "Check the game folder and write permissions. The server will retry.");
        if (!details.getText().equals(info)) { details.setText(info); details.setCaretPosition(0); }
    }
}
