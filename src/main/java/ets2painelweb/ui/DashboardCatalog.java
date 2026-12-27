package ets2painelweb.ui;

import ets2painelweb.catalog.*;
import ets2painelweb.config.PersistedSettings;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.function.Consumer;

import static ets2painelweb.Language.tr;
import static ets2painelweb.ui.WindowComponents.*;

/** Direct links to all panels using the same skin IDs as the web menu. */
final class DashboardCatalog {
    private record Entry(String id, String keywords, JTextArea address, JButton qr, String key, JPanel card) {}
    private record Section(String category, String label, JToggleButton button) {}
    private final Map<String, Section> sections = new LinkedHashMap<>();
    private final Map<String, JLabel> headings = new LinkedHashMap<>();

    final JPanel page = new JPanel();
    private final JPanel header = new JPanel(new BorderLayout(16, 8));
    private final List<java.util.function.IntConsumer> layouts = new ArrayList<>();
    private final List<Entry> entries = new ArrayList<>();
    private record Preview(Path file, JLabel label, String title) {}
    private record Loaded(Preview preview, BufferedImage image) {}
    private final List<Preview> previews = new ArrayList<>();
    private final SwingWorker<Void, Loaded> loader;
    private final Path skins;
    private final Consumer<String> open;
    private final Consumer<String> copy;

    private final PersistedSettings settings;
    private final JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEADING, 4, 0));
    private final ButtonGroup choices = new ButtonGroup();
    private String selected = "all";

    DashboardCatalog(Path html, PersistedSettings settings, Consumer<String> open, Consumer<String> copy) {
        this(html, settings, open, copy, new PreviewCache());
    }

    DashboardCatalog(Path html, PersistedSettings settings, Consumer<String> open, Consumer<String> copy,
                     PreviewCache cache) {
        page.setLayout(new BoxLayout(page, BoxLayout.Y_AXIS));
        page.setBorder(BorderFactory.createEmptyBorder(0, 16, 4, 16));
        this.skins = html.resolve("skins");
        this.settings = settings;
        this.open = open;
        this.copy = copy;
        var panels = PanelCatalog.read(html);
        addFilter("all", tr("Все", "All"));
        for (String group : List.of("modern", "classic", "custom")) {
            if (panels.stream().anyMatch(p -> p.category().equals(group))) addFilter(group, caption(group));
        }
        addFilter("favorites", tr("Избранное", "Favorites"));
        filters.setOpaque(false);
        search.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { filter(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { filter(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { filter(); }
        });
        String prompt = tr("Поиск по названию или марке", "Search by name or brand");
        search.getAccessibleContext().setAccessibleName(prompt);
        search.putClientProperty("JTextField.placeholderText", prompt);
        search.putClientProperty("JTextField.leadingIcon", DashboardIcon.SEARCH);
        search.putClientProperty("JTextField.showClearButton", true);
        JPanel heading = new JPanel(new BorderLayout(12, 0));
        heading.add(label(tr("Панели", "Panels"), 28, true));
        heading.add(count, BorderLayout.EAST);
        header.setBorder(BorderFactory.createEmptyBorder(14, 16, 6, 16));
        header.add(heading, BorderLayout.WEST);
        header.add(search);
        header.add(filters, BorderLayout.SOUTH);
        for (String category : List.of("modern", "classic", "custom")) {
            panels.stream().filter(panel -> panel.category().equals(category))
                    .sorted(Comparator.comparingInt((PanelDefinition p) -> switch (p.collection()) {
                        case "template" -> 2;
                        case "universal", "unknown" -> 1;
                        default -> 0;
                    }).thenComparing(PanelDefinition::brand, String.CASE_INSENSITIVE_ORDER))
                    .forEach(this::addPanel);
        }
        page.add(empty);
        filter();
        loader = new SwingWorker<>() {
            @Override protected Void doInBackground() {
                for (var preview : previews) {
                    if (isCancelled()) break;
                    publish(new Loaded(preview, cache.read(preview.file())));
                }
                return null;
            }

            @Override protected void process(List<Loaded> results) {
                if (isCancelled()) return;
                for (var loaded : results) {
                    var view = loaded.preview();
                    if (loaded.image() != null) {
                        view.label().setText(null);
                        view.label().setIcon(new ImageIcon(loaded.image(), view.title()));
                    } else {
                        view.label().setText(tr("Нет превью", "No preview"));
                    }
                }
            }
        };
        loader.execute();
    }

    private final JLabel empty = new JLabel(tr("Нет панелей в этой категории", "No dashboards in this category"));

    private static String caption(String group) {
        return switch (group) {
            case "modern" -> tr("Современные", "Modern");
            case "classic" -> tr("Классические", "Classic");
            default -> tr("Пользовательские", "Custom");
        };
    }

    private void addFilter(String id, String label) {
        var button = new JToggleButton(label, selected.equals(id));
        choices.add(button);
        filters.add(button);
        button.addActionListener(event -> {
            selected = id;
            filter();
        });
    }

    private Section addSectionHeader(PanelDefinition panel, String key) {
        headings.computeIfAbsent(panel.category(), category -> {
            var heading = label(caption(category), 16, true);
            heading.setAlignmentX(Component.LEFT_ALIGNMENT);
            heading.setBorder(BorderFactory.createEmptyBorder(10, 0, 6, 0));
            page.add(heading);
            return heading;
        });
        String title = switch (panel.collection()) {
            case "template" -> tr("Шаблоны", "Templates");
            case "universal" -> tr("Универсальные", "Universal");
            case "unknown" -> tr("Без марки", "No brand");
            default -> panel.brand();
        };
        var button = new JToggleButton(title, DashboardIcon.EXPAND);
        button.setAlignmentX(Component.LEFT_ALIGNMENT);
        button.setHorizontalAlignment(SwingConstants.LEADING);
        button.setMaximumSize(new Dimension(Integer.MAX_VALUE, button.getPreferredSize().height + 8));
        button.addActionListener(event -> {
            if (!settings.update(draft -> {
                if (!draft.collapsedGroups.remove(key)) draft.collapsedGroups.add(key);
            })) JOptionPane.showMessageDialog(page, tr("Не удалось сохранить состояние группы.",
                    "Could not save group state."));
            filter();
        });
        page.add(button);
        return new Section(panel.category(), title, button);
    }

    private final JLabel count = label("", 14, false);
    private final JTextField search = new JTextField();

    private void filter() {
        String query = search.getText().strip().toLowerCase(java.util.Locale.ROOT);
        Map<String, Integer> counts = new LinkedHashMap<>();
        int matched = 0;
        for (var entry : entries) {
            String category = sections.get(entry.key()).category();
            boolean matches = selected.equals("all") || selected.equals(category)
                    || (selected.equals("favorites") && settings.favorites.contains(entry.id()));
            matches &= entry.keywords().contains(query);
            if (matches) {
                matched++;
                counts.merge(category, 1, Integer::sum);
                counts.merge(entry.key(), 1, Integer::sum);
            }
            entry.card().setVisible(matches && !settings.collapsedGroups.contains(entry.key()));
        }
        headings.forEach((category, heading) -> {
            heading.setVisible(counts.containsKey(category));
            heading.setText(caption(category) + "   " + counts.getOrDefault(category, 0));
        });
        sections.forEach((key, section) -> {
            boolean expanded = !settings.collapsedGroups.contains(key);
            var button = section.button();
            button.setVisible(counts.containsKey(key));
            button.setSelected(expanded);
            button.setIcon(expanded ? DashboardIcon.COLLAPSE : DashboardIcon.EXPAND);
            button.setText(section.label() + "   " + counts.getOrDefault(key, 0));
        });
        count.setText(matched + tr(" из ", " of ") + entries.size());
        empty.setVisible(counts.isEmpty());
        page.revalidate();
        page.repaint();
    }

    private void toggle(String id, JButton star) {
        if (!settings.update(draft -> {
            if (!draft.favorites.remove(id)) draft.favorites.add(id);
        })) {
            JOptionPane.showMessageDialog(page, tr("Не удалось сохранить избранное.", "Could not save favorites."),
                    tr("Избранное", "Favorites"), JOptionPane.WARNING_MESSAGE);
            return;
        }
        styleFavorite(id, star);
        filter();
    }

    private void styleFavorite(String id, JButton star) {
        boolean saved = settings.favorites.contains(id);
        star.setIcon(DashboardIcon.STAR);
        star.putClientProperty("JButton.buttonType", "borderless");
        star.getAccessibleContext().setAccessibleName(saved ? tr("Убрать из избранного", "Remove from favorites") : tr("В избранное", "Add to favorites"));
        star.setForeground(saved ? new Color(0xe4a11b) : mutedColor());
    }

    private void addPanel(PanelDefinition panel) {
        String id = panel.id();
        String language = tr("ru", "en");
        String title = panel.title(language);
        String key = panel.category() + "/" + panel.collection();
        sections.computeIfAbsent(key, k -> addSectionHeader(panel, k));
        String description = panel.description(language);
        String credit = panel.credit(language);
        if (title.startsWith("<")) title = " " + title;
        JPanel row = new JPanel(new BorderLayout(14, 0));
        row.setOpaque(false);
        JLabel picture = preview(id, title);
        row.add(picture, BorderLayout.WEST);
        JPanel details = new JPanel(new BorderLayout(0, 6));
        details.setOpaque(false);
        JPanel info = new JPanel(new BorderLayout(0, 4));
        info.setOpaque(false);
        JPanel heading = new JPanel(new BorderLayout());
        heading.setOpaque(false);
        heading.add(label(title, 18, true), BorderLayout.CENTER);
        info.add(heading, BorderLayout.NORTH);
        JTextArea summary = new JTextArea(description);
        if (!description.isBlank() && !description.equals(credit)) {
            summary.setFont(UIManager.getFont("Label.font"));
            ((javax.swing.text.DefaultCaret) summary.getCaret()).setUpdatePolicy(javax.swing.text.DefaultCaret.NEVER_UPDATE);
            summary.setLineWrap(true);
            summary.setWrapStyleWord(true);
            summary.setEditable(false);
            summary.setOpaque(false);
            info.add(summary, BorderLayout.CENTER);
        }
        if (!credit.isBlank()) {
            JLabel author = new JLabel(tr("Автор · ", "Author · ") + credit);
            author.setForeground(mutedColor());
            info.add(author, BorderLayout.SOUTH);
        }
        details.add(info, BorderLayout.NORTH);
        JTextArea address = new JTextArea();
        address.setFont(ThemeManager.font(false, 13));
        address.setForeground(mutedColor());
        address.setEditable(false);
        address.setOpaque(false);
        ((javax.swing.text.DefaultCaret) address.getCaret()).setUpdatePolicy(javax.swing.text.DefaultCaret.NEVER_UPDATE);
        address.setLineWrap(true);
        address.setWrapStyleWord(true);
        details.add(address, BorderLayout.CENTER);
        JButton qr = button(tr("QR-код", "QR code"), () -> DashboardQrPanel.showLargeCode(page, address.getText()));
        JButton star = new JButton();
        styleFavorite(id, star);
        heading.add(star, BorderLayout.EAST);
        star.setToolTipText(tr("Избранное", "Favorites"));
        star.addActionListener(event -> toggle(id, star));
        JPanel controls = actions(primaryButton(tr("Открыть", "Open"), () -> open.accept(address.getText())),
                button(tr("Копировать", "Copy"), () -> copy.accept(address.getText())), qr);
        details.add(controls, BorderLayout.SOUTH);
        int buttonWidth = controls.getPreferredSize().width;
        layouts.add(width -> {
            Insets padding = row.getInsets();
            int inner = width - padding.left - padding.right;
            int beside = inner - PreviewCache.WIDTH - 14;
            boolean stacked = beside < Math.max(330, buttonWidth);
            BorderLayout layout = (BorderLayout) row.getLayout();
            String position = stacked ? BorderLayout.NORTH : BorderLayout.WEST;
            if (!position.equals(layout.getConstraints(picture))) {
                row.remove(picture);
                row.add(picture, position);
                layout.setVgap(stacked ? 10 : 0);
            }
            int textWidth = Math.max(1, stacked ? inner : beside);
            wrapButtons(controls, textWidth);
            for (JTextArea text : List.of(summary, address)) {
                text.setSize(textWidth, Short.MAX_VALUE);
                text.invalidate();
            }
            row.invalidate();
        });
        row.add(details, BorderLayout.CENTER);
        JPanel tile = new JPanel(new BorderLayout());
        tile.setOpaque(false);
        tile.add(framed(row));
        tile.setBorder(BorderFactory.createEmptyBorder(8, 0, 8, 0));
        tile.setAlignmentX(Component.LEFT_ALIGNMENT);
        page.add(tile);
        entries.add(new Entry(id, (id + " " + title + " " + panel.brand()).toLowerCase(java.util.Locale.ROOT), address, qr, key, tile));
    }

    void updateAddress(Ipv4NetworkInterface network, String baseUrl) {
        for (Entry entry : entries) {
            String url = baseUrl.isEmpty() ? "" : baseUrl + "dashboard-host.html?skin=" + URLEncoder.encode(entry.id(), StandardCharsets.UTF_8);
            entry.address().setText(url);

            entry.address().setToolTipText(url);
            entry.qr().setEnabled(!url.isEmpty() && !network.localOnly());
            entry.qr().setToolTipText(network.localOnly()
                    ? tr("Выберите адаптер в разделе «Сеть».", "Select an adapter under Network.") : null);
        }
    }

    private JLabel preview(String id, String title) {
        JLabel label = new JLabel(tr("Загрузка…", "Loading…"), SwingConstants.CENTER);
        label.setPreferredSize(new Dimension(PreviewCache.WIDTH, PreviewCache.HEIGHT));
        Path file = skins.resolve(id).resolve(tr("dashboard.jpg", "dashboard.en.jpg"));
        previews.add(new Preview(file, label, title));
        label.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        label.setToolTipText(tr("Увеличить превью", "Enlarge preview"));
        label.setFocusable(true);
        label.setBorder(BorderFactory.createEmptyBorder());
        label.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e) && e.getClickCount() == 1) enlarge(label, file, title);
            }
        });
        label.registerKeyboardAction(e -> enlarge(label, file, title), KeyStroke.getKeyStroke("ENTER"), JComponent.WHEN_FOCUSED);
        return label;
    }

    private void enlarge(JLabel label, Path path, String title) {
        if (label.getIcon() == null || !label.isEnabled()) return;
        Rectangle bounds = label.getGraphicsConfiguration().getBounds();
        label.setEnabled(false);
        new SwingWorker<ImageIcon, Void>() {
            protected ImageIcon doInBackground() throws Exception {
                Path source = java.nio.file.Files.isRegularFile(path) ? path : path.resolveSibling("dashboard.jpg");
                var image = javax.imageio.ImageIO.read(source.toFile());
                if (image == null) throw new java.io.IOException();
                double scale = Math.min(bounds.width * .8 / image.getWidth(), bounds.height * .75 / image.getHeight());
                int w = Math.max(1, (int)(image.getWidth() * scale));
                int h = Math.max(1, (int)(image.getHeight() * scale));
                return new ImageIcon(image.getScaledInstance(w, h, Image.SCALE_SMOOTH));
            }
            protected void done() {
                label.setEnabled(true);
                if (!label.isShowing()) return;
                try {
                    JOptionPane.showMessageDialog(page, new JLabel(get()), title, JOptionPane.PLAIN_MESSAGE);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } catch (java.util.concurrent.ExecutionException ex) {
                    JOptionPane.showMessageDialog(page, tr("Нет превью", "No preview"));
                }
            }
        }.execute();
    }

    JScrollPane scrollPane() {
        // Only this page reflows. Other settings pages keep their normal scroll policy.
        class CatalogView extends JPanel implements Scrollable {
            CatalogView() {
                super(new BorderLayout());
                add(page, BorderLayout.NORTH);
            }
            public boolean getScrollableTracksViewportWidth() { return true; }
            public boolean getScrollableTracksViewportHeight() { return false; }
            public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
            public int getScrollableUnitIncrement(Rectangle r, int axis, int direction) { return 16; }
            public int getScrollableBlockIncrement(Rectangle r, int axis, int direction) { return Math.max(16, r.height-16); }
        }
        var scroll = new JScrollPane(new CatalogView());
        scroll.setColumnHeaderView(header);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        var viewport = scroll.getViewport();
        // Start at the first group after initial layout, preserving subsequent scroll positions.
        scroll.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override public void componentShown(java.awt.event.ComponentEvent e) {
                scroll.removeComponentListener(this);
                SwingUtilities.invokeLater(() -> viewport.setViewPosition(new Point()));
            }
        });
        viewport.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override public void componentResized(java.awt.event.ComponentEvent e) {
                reflow(viewport.getWidth());
            }
        });
        return scroll;
    }

    void reflow(int width) {
        Insets border = page.getInsets();
        int available = width - border.left - border.right;
        if (available <= 0) return;
        wrapButtons(filters, available);
        header.revalidate();
        for (var layout : layouts) layout.accept(available);
        page.revalidate();
    }

    // FlowLayout wraps controls but reports the height of just one row.
    private static void wrapButtons(JPanel panel, int width) {
        var flow = (FlowLayout) panel.getLayout();
        flow.setVgap(4);
        int used = 0, height = flow.getVgap(), line = 0;
        for (Component button : panel.getComponents()) {
            Dimension size = button.getPreferredSize();
            if (used > 0 && used + size.width > width - 2*flow.getHgap()) {
                height += line + flow.getVgap();
                used = line = 0;
            }
            used += size.width + flow.getHgap();
            line = Math.max(line, size.height);
        }
        panel.setPreferredSize(new Dimension(width, height + line + flow.getVgap()));
    }

    void dispose() {
        loader.cancel(false);
    }
}
