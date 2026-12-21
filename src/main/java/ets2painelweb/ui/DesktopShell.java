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
        JPanel root = new JPanel(new BorderLayout());
        root.add(header(icon, menu), BorderLayout.NORTH);
        root.add(sidebar(selected, navigate), BorderLayout.WEST);
        root.add(content, BorderLayout.CENTER);
        JPanel footer = new JPanel(new BorderLayout());
        footer.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, borderColor()),
                new EmptyBorder(15, 17, 15, 17)));
        online.setIcon(DashboardIcon.DOT);
        footer.add(online, BorderLayout.WEST);
        JLabel version = label("TCP " + port + " · v" + AppConfig.version(), 14, false);
        version.setForeground(mutedColor());
        footer.add(version, BorderLayout.EAST);
        root.add(footer, BorderLayout.SOUTH);
        return root;
    }

    private static JPanel header(Image icon, JMenuBar menu) {
        JPanel header = new JPanel(new BorderLayout(10, 0));
        header.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, borderColor()),
                new EmptyBorder(14, 17, 14, 12)));
        if (icon != null) header.add(new JLabel(new ImageIcon(icon.getScaledInstance(44, 44, Image.SCALE_SMOOTH))), BorderLayout.WEST);
        JPanel brand = new JPanel(new GridLayout(2, 1));
        brand.putClientProperty(COMPONENT_TITLE_BAR_CAPTION, true);
        brand.add(label("ETS2 Dashboard Web", 16, true));
        JLabel version = label(tr("Версия ", "Version ") + AppConfig.version(), 14, false);
        version.setForeground(mutedColor());
        brand.add(version);
        header.add(brand, BorderLayout.CENTER);
        JPanel tools = new JPanel(new GridBagLayout());
        menu.setOpaque(false);
        menu.putClientProperty(COMPONENT_TITLE_BAR_CAPTION, false);
        tools.add(menu);
        JPanel buttons = new JPanel();
        buttons.putClientProperty(FULL_WINDOW_CONTENT_BUTTONS_PLACEHOLDER, "win horizontal");
        tools.add(buttons);
        header.add(tools, BorderLayout.EAST);
        return header;
    }

    private static JPanel sidebar(Page selected, Consumer<Page> navigate) {
        JPanel nav = new JPanel();
        nav.setLayout(new BoxLayout(nav, BoxLayout.Y_AXIS));
        nav.setBorder(new EmptyBorder(16, 16, 0, 0));
        nav.setPreferredSize(new Dimension(166, 0));
        ButtonGroup group = new ButtonGroup();
        for (Page page : Page.values()) {
            if (page == Page.SETTINGS) {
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
                        g.setColor(isSelected() ? new Color(dark ? 0x292b3b : 0xdae6fc)
                                : new Color(dark ? 0x3c4053 : 0xe6ecf6));
                        g.fillRoundRect(0, 0, getWidth(), getHeight(), 16, 16);
                        if (hasFocus()) {
                            g.setColor(mutedColor());
                            g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 16, 16);
                        }
                        g.dispose();
                    }
                    super.paintComponent(graphics);
                }
            };
            button.setContentAreaFilled(false);
            button.setRolloverEnabled(true);
            button.setOpaque(false);
            button.setHorizontalAlignment(SwingConstants.LEFT);
            button.setFont(button.getFont().deriveFont(Font.PLAIN, 15f));
            button.setIconTextGap(9);
            button.setBorder(new EmptyBorder(0, 10, 0, 6));
            button.setFocusPainted(true);
            button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
            button.setPreferredSize(new Dimension(150, 42));
            button.setAlignmentX(Component.LEFT_ALIGNMENT);
            button.setSelected(selected == page);
            button.addActionListener(e -> navigate.accept(page));
            group.add(button);
            nav.add(button);
            nav.add(Box.createVerticalStrut(3));
        }
        return nav;
    }
}
