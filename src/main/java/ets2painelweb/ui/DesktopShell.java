package ets2painelweb.ui;

import ets2painelweb.config.AppConfig;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.function.Consumer;

import static com.formdev.flatlaf.FlatClientProperties.*;
import static ets2painelweb.Language.tr;
import static ets2painelweb.ui.WindowComponents.*;

final class DesktopShell {
    static final int HEADER_HEIGHT = 51;

    private DesktopShell() {}

    enum Page { OVERVIEW, PANELS, MAPS, NETWORK, KEYS, PLUGINS, LOGS, SETTINGS }

    static String pageName(Page page) {
        return switch (page) {
            case OVERVIEW -> tr("Обзор", "Overview");
            case PANELS -> tr("Панели", "Panels");
            case MAPS -> tr("Карты", "Maps");
            case NETWORK -> tr("Сеть", "Network");
            case KEYS -> tr("Управление", "Controls");
            case PLUGINS -> tr("Плагины", "Plugins");
            case LOGS -> tr("Журнал", "Logs");
            case SETTINGS -> tr("Настройки", "Settings");
        };
    }

    static JPanel build(Image icon, JMenuBar menu, JComponent content, JLabel online,
                        int port, Page selected, Consumer<Page> navigate) {
        return build(icon, menu, content, online, port, selected, navigate, false, value -> true);
    }

    static JPanel build(Image icon, JMenuBar menu, JComponent content, JLabel online,
                        int port, Page selected, Consumer<Page> navigate, boolean collapsed,
                        java.util.function.Predicate<Boolean> save) {
        ButtonGroup group = new ButtonGroup();
        JPanel nav = sidebar(selected, navigate, group);
        var buttons = java.util.Collections.list(group.getElements());
        AbstractButton settings = buttons.getLast();
        JPanel bottom = new JPanel();
        bottom.setAlignmentX(Component.LEFT_ALIGNMENT);
        nav.add(bottom);
        JPanel root = new JPanel(new BorderLayout());
        JButton toggle = new JButton();
        toggle.putClientProperty("JButton.buttonType", "borderless");
        toggle.setIcon(DashboardIcon.SIDEBAR);
        toggle.setMargin(new Insets(0, 0, 0, 0));
        toggle.setPreferredSize(new Dimension(38, 36));
        Consumer<Boolean> resize = compact -> {
            nav.setPreferredSize(new Dimension(compact ? 64 : 200, 0));
            String hint = compact ? tr("Развернуть меню", "Expand menu") : tr("Свернуть меню", "Collapse menu");
            toggle.setToolTipText(hint);
            toggle.getAccessibleContext().setAccessibleName(hint);
            bottom.removeAll();
            bottom.setLayout(new BorderLayout(4, 4));
            bottom.add(toggle, compact ? BorderLayout.NORTH : BorderLayout.EAST);
            bottom.add(settings, BorderLayout.CENTER);
            bottom.setMaximumSize(new Dimension(Integer.MAX_VALUE, compact ? 80 : 40));
            for (AbstractButton b : buttons) {
                b.setText(compact ? null : b.getToolTipText());
                b.setHorizontalAlignment(compact ? SwingConstants.CENTER : SwingConstants.LEFT);
                b.setBorder(compact ? new EmptyBorder(0, 0, 0, 0) : new EmptyBorder(0, 10, 0, 6));
            }
            for (Component child : nav.getComponents())
                if (child instanceof JLabel) child.setVisible(!compact);
            bottom.revalidate();
            root.revalidate();
            root.repaint();
        };
        resize.accept(collapsed);
        toggle.addActionListener(e -> {
            boolean next = nav.getPreferredSize().width != 64;
            if (save.test(next)) resize.accept(next);
        });
        JPanel header = header(icon, menu);
        root.add(header, BorderLayout.NORTH);
        root.add(nav, BorderLayout.WEST);
        root.addPropertyChangeListener("currentPage", e -> {
            for (AbstractButton b : buttons)
                if (b.getClientProperty("page") == e.getNewValue())
                    b.setSelected(true);
        });
        Color chrome = new Color(ThemeManager.isDark() ? 0x101a24 : 0xe9f0f4);
        surface(nav, chrome);
        surface(header, chrome);
        root.add(content, BorderLayout.CENTER);
        JPanel footer = new JPanel(new BorderLayout());
        footer.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, borderColor()),
                new EmptyBorder(9, 17, 9, 17)));
        online.setIcon(DashboardIcon.DOT);
        footer.add(online, BorderLayout.WEST);
        JLabel version = label("TCP " + port + " · v" + AppConfig.version(), 14, false);
        version.setForeground(mutedColor());
        root.addPropertyChangeListener("tcpPort", e ->
                version.setText("TCP " + e.getNewValue() + " · v" + AppConfig.version()));
        footer.add(version, BorderLayout.EAST);
        surface(footer, chrome);
        root.add(footer, BorderLayout.SOUTH);
        return root;
    }

    private static JPanel header(Image icon, JMenuBar menu) {
        JPanel header = new JPanel(new BorderLayout(10, 0));
        header.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, borderColor()),
                new EmptyBorder(7, 17, 7, 8)));
        if (icon != null) header.add(new JLabel(new ImageIcon(icon.getScaledInstance(36, 36, Image.SCALE_SMOOTH))), BorderLayout.WEST);
        JPanel brand = new JPanel(new GridLayout(1, 1));
        brand.putClientProperty(COMPONENT_TITLE_BAR_CAPTION, true);
        brand.add(label("ETS2 Dashboard Web", 16, true));
        header.add(brand, BorderLayout.CENTER);
        JPanel tools = new JPanel(new GridBagLayout());
        menu.setOpaque(false);
        menu.putClientProperty(COMPONENT_TITLE_BAR_CAPTION, false);
        tools.add(menu);
        if (com.formdev.flatlaf.ui.FlatNativeWindowBorder.isSupported()) {
            var divider = new JSeparator(SwingConstants.VERTICAL);
            divider.setPreferredSize(new Dimension(1, 18));
            tools.add(Box.createHorizontalStrut(6));
            tools.add(divider);
        }
        JPanel buttons = new JPanel();
        buttons.putClientProperty(FULL_WINDOW_CONTENT_BUTTONS_PLACEHOLDER, "win horizontal");
        tools.add(buttons);
        header.add(tools, BorderLayout.EAST);
        header.setPreferredSize(new Dimension(header.getPreferredSize().width, HEADER_HEIGHT));
        return header;
    }

    private static JPanel sidebar(Page selected, Consumer<Page> navigate, ButtonGroup group) {
        JPanel nav = new JPanel();
        nav.setLayout(new BoxLayout(nav, BoxLayout.Y_AXIS));
        nav.setBorder(new EmptyBorder(10, 9, 10, 9));
        nav.setPreferredSize(new Dimension(166, 0));
        for (Page page : Page.values()) {
            if (page == Page.OVERVIEW || page == Page.NETWORK) {
                JLabel groupName = label(page == Page.OVERVIEW ? tr("РАБОЧАЯ ОБЛАСТЬ", "WORKSPACE")
                        : tr("КОНФИГУРАЦИЯ", "CONFIGURATION"), 10, true);
                groupName.setForeground(mutedColor());
                groupName.setBorder(new EmptyBorder(10, 8, 8, 0));
                nav.add(groupName);
            }
            if (page == Page.SETTINGS) {
                nav.add(Box.createVerticalGlue());
                nav.add(Box.createVerticalStrut(10));
                JSeparator line = new JSeparator();
                line.setForeground(borderColor());
                line.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
                line.setAlignmentX(Component.LEFT_ALIGNMENT);
                nav.add(line);
                nav.add(Box.createVerticalStrut(10));
            }
            JToggleButton button = new JToggleButton(pageName(page), DashboardIcon.valueOf(page.name())) {
                @Override protected void paintComponent(Graphics graphics) {
                    if (isSelected() || getModel().isRollover() || hasFocus()) {
                        Graphics2D g = (Graphics2D) graphics.create();
                        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                        boolean dark = ThemeManager.isDark();
                        g.setColor(isSelected() ? new Color(dark ? 0x173731 : 0xcdf3ed)
                                : new Color(dark ? 0x20323d : 0xdce9ee));
                        g.fillRoundRect(0, 0, getWidth(), getHeight(), 16, 16);
                        if (isSelected()) {
                            g.setColor(getForeground());
                            g.fillRoundRect(0, 9, 3, getHeight()-18, 3, 3);
                        }
                        if (hasFocus()) {
                            g.setColor(mutedColor());
                            g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
                        }
                        g.dispose();
                    }
                    super.paintComponent(graphics);
                }
            };
            button.setToolTipText(pageName(page));
            button.getAccessibleContext().setAccessibleName(pageName(page));
            button.addItemListener(e -> button.setForeground(button.isSelected()
                    ? new Color(ThemeManager.isDark() ? 0x64dfcc : 0x006459) : UIManager.getColor("Label.foreground")));
            button.setContentAreaFilled(false);
            button.setRolloverEnabled(true);
            button.setOpaque(false);
            button.setHorizontalAlignment(SwingConstants.LEFT);
            button.setFont(ThemeManager.font(false, 15f));
            button.setIconTextGap(9);
            button.setBorder(new EmptyBorder(0, 10, 0, 6));
            button.setFocusPainted(true);
            button.setMinimumSize(new Dimension(36, 34));
            button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
            button.setPreferredSize(new Dimension(150, 40));
            button.setAlignmentX(Component.LEFT_ALIGNMENT);
            button.setSelected(selected == page);
            button.putClientProperty("page", page);
            button.addActionListener(e -> navigate.accept(page));
            group.add(button);
            if (page == Page.SETTINGS) continue;
            nav.add(button);
            nav.add(Box.createVerticalStrut(3));
        }
        return nav;
    }
}
