package selfmc.ui;

import selfmc.i18n.I18n;
import selfmc.model.AppConfig;
import selfmc.service.*;
import selfmc.cloud.AuthService;
import selfmc.cloud.CloudSyncService;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.Map;

public class MainFrame extends JFrame {
    private final AppConfig config;
    private final DownloadService downloadService = new DownloadService();
    private final VersionService versionService = new VersionService(downloadService);
    private final JavaManager javaManager = new JavaManager(downloadService);
    private final InstallService installService = new InstallService(downloadService, versionService);
    private final LaunchService launchService = new LaunchService(downloadService);
    private final AuthService authService = new AuthService();
    private final CloudSyncService cloudSyncService = new CloudSyncService(authService);

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel content = new JPanel(cardLayout);
    private final Map<String, NavButton> navButtons = new LinkedHashMap<>();

    private WelcomePanel welcomePanel;
    private AccountsPanel accountsPanel;
    private VersionsPanel versionsPanel;
    private SettingsPanel settingsPanel;
    private UpdatesPanel updatesPanel;
    private MessengerPanel messengerPanel;
    private MatrixRainPanel matrixRainPanel;
    private JLabel logoLabel;
    private TrayIcon launchTrayIcon;

    public MainFrame(AppConfig config) {
        super("SelfMC");
        this.config = config;
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1100, 700));
        setSize(1756, 957);
        setLocationRelativeTo(null);
        setIconImages(loadIcons());

        JPanel root = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics g) {
                g.setColor(Theme.BG);
                g.fillRect(0,0,getWidth(),getHeight());
                super.paintComponent(g);
            }
        };
        root.setOpaque(false);
        setContentPane(root);

        root.add(buildSidebar(), BorderLayout.WEST);

        content.setOpaque(false);
        root.add(content, BorderLayout.CENTER);

        welcomePanel = new WelcomePanel(config);
        accountsPanel = new AccountsPanel(config, this::refreshAll, authService, cloudSyncService);
        versionsPanel = new VersionsPanel(config, versionService, installService, javaManager, launchService, this);
        settingsPanel = new SettingsPanel(config, this::refreshAll, authService, cloudSyncService);
        updatesPanel = new UpdatesPanel(config);
        messengerPanel = new MessengerPanel(config, authService, cloudSyncService, this::refreshAll);

        content.add(welcomePanel, "welcome");
        content.add(accountsPanel, "accounts");
        content.add(versionsPanel, "versions");
        content.add(messengerPanel, "messenger");
        content.add(settingsPanel, "settings");
        content.add(updatesPanel, "updates");

        // default page
        if (!config.isWelcomeSeen()) {
            showPage("welcome");
        } else {
            showPage("versions");
        }

        matrixRainPanel = new MatrixRainPanel();
        setGlassPane(matrixRainPanel);
        updateThemeEffects();

        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) {
                config.save();
            }
        });
    }

    private JPanel sidePanel;
    private JPanel buildSidebar() {
        JPanel side = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                g.setColor(Theme.SIDEBAR);
                g.fillRect(0,0,getWidth(),getHeight());
                super.paintComponent(g);
            }
        };
        sidePanel = side;
        side.setPreferredSize(new Dimension(240, 0));
        side.setOpaque(false);
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setBorder(new EmptyBorder(24, 16, 20, 16));

        // Brand
        JPanel brand = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        brand.setOpaque(false);
        brand.setAlignmentX(Component.LEFT_ALIGNMENT);
        brand.setMaximumSize(new Dimension(220, 56));

        logoLabel = new JLabel();
        updateLogo();
        brand.add(logoLabel);

        JPanel nameBox = new JPanel();
        nameBox.setOpaque(false);
        nameBox.setLayout(new BoxLayout(nameBox, BoxLayout.Y_AXIS));
        JLabel name = Theme.title("SelfMC", 22f);
        JLabel sub = Theme.label(I18n.getLocale().get("app.tagline"), 12f, Theme.MUTED);
        nameBox.add(name);
        nameBox.add(sub);
        brand.add(nameBox);
        side.add(brand);

        side.add(Box.createVerticalStrut(28));

        JLabel navLabel = Theme.label(I18n.getLocale().get("nav.menu"), 11f, new Color(120, 130, 150));
        navLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        navLabel.setBorder(new EmptyBorder(0, 10, 8, 0));
        side.add(navLabel);

        addNav(side, "welcome", I18n.getLocale().get("nav.home"), "/icons/home.svg");
        addNav(side, "accounts", I18n.getLocale().get("nav.accounts"), "/icons/accounts.svg");
        addNav(side, "versions", I18n.getLocale().get("nav.versions"), "/icons/versions.svg");
        addNav(side, "messenger", I18n.getLocale().get("nav.messenger"), "/icons/chat.svg");
        addNav(side, "settings", I18n.getLocale().get("nav.settings"), "/icons/settings.svg");
        addNav(side, "updates", I18n.getLocale().get("nav.updates"), "/icons/update.svg");

        side.add(Box.createVerticalGlue());

        // bottom account card
        JPanel acct = new JPanel(new BorderLayout(10, 0));
        acct.setOpaque(false);
        acct.setAlignmentX(Component.LEFT_ALIGNMENT);
        acct.setMaximumSize(new Dimension(220, 60));
        acct.setBorder(new EmptyBorder(12, 8, 0, 8));

        JLabel acctTitle = Theme.label(I18n.getLocale().get("nav.account"), 11f, Theme.MUTED);
        JLabel acctName = Theme.label("", 13f, Theme.TEXT);
        acctName.setName("sidebarAccountName");
        JPanel acctText = new JPanel();
        acctText.setOpaque(false);
        acctText.setLayout(new BoxLayout(acctText, BoxLayout.Y_AXIS));
        acctText.add(acctTitle);
        acctText.add(Box.createVerticalStrut(2));
        acctText.add(acctName);
        acct.add(acctText, BorderLayout.CENTER);
        side.add(acct);

        updateSidebarAccount(acctName);
        return side;
    }

    private void addNav(JPanel side, String key, String label, String iconPath) {
        NavButton btn = new NavButton(label, loadNamedIcon(iconPath, 20));
        btn.setAlignmentX(Component.LEFT_ALIGNMENT);
        btn.setMaximumSize(new Dimension(220, 44));
        btn.addActionListener(e -> showPage(key));
        navButtons.put(key, btn);
        side.add(btn);
        side.add(Box.createVerticalStrut(6));
    }

    public void showPage(String key) {
        cardLayout.show(content, key);
        navButtons.forEach((k, b) -> b.setActive(k.equals(key)));
        if ("welcome".equals(key)) {
            config.setWelcomeSeen(true);
            config.save();
        }
        if ("accounts".equals(key)) accountsPanel.refresh();
        if ("versions".equals(key)) versionsPanel.refreshInstalledMarker();
        if ("settings".equals(key)) settingsPanel.refresh();
        if ("messenger".equals(key)) messengerPanel.onShow();
        refreshAll();
    }

    public void refreshAll() {
        // update sidebar account name
        updateSidebarAccount(findSidebarAccountLabel(getContentPane()));
        accountsPanel.refresh();
        versionsPanel.updatePlayInfo();
        updateThemeEffects();
        updateLogo();
        updateMessengerNavState();
        if (messengerPanel != null) messengerPanel.refreshAuthState();
        if (settingsPanel != null) settingsPanel.refreshGoogleStatus();
    }

    private void updateMessengerNavState() {
        NavButton b = navButtons.get("messenger");
        if (b == null) return;
        boolean logged = authService != null && authService.isLoggedIn();
        b.setLocked(!logged);
        b.setToolTipText(logged ? null : I18n.getLocale().get("messenger.locked_hint"));
    }

    public AuthService getAuthService() { return authService; }
    public CloudSyncService getCloudSyncService() { return cloudSyncService; }

    public synchronized void hideForMinecraftLaunch() {
        Runnable r = () -> {
            boolean trayOk = false;
            if (SystemTray.isSupported()) {
                try {
                    if (launchTrayIcon == null) {
                        PopupMenu menu = new PopupMenu();
                        MenuItem open = new MenuItem(I18n.getLocale().get("tray.open"));
                        open.addActionListener(e -> SwingUtilities.invokeLater(this::restoreFromMinecraftLaunch));
                        MenuItem exit = new MenuItem(I18n.getLocale().get("tray.close"));
                        exit.addActionListener(e -> {
                            config.save();
                            dispose();
                            System.exit(0);
                        });
                        menu.add(open);
                        menu.add(exit);
                        launchTrayIcon = new TrayIcon(renderLogoIcon(64), "SelfMC", menu);
                        launchTrayIcon.setImageAutoSize(true);
                        launchTrayIcon.addActionListener(e -> SwingUtilities.invokeLater(this::restoreFromMinecraftLaunch));
                    }
                    SystemTray tray = SystemTray.getSystemTray();
                    boolean present = false;
                    for (TrayIcon ti : tray.getTrayIcons()) if (ti == launchTrayIcon) { present = true; break; }
                    if (!present) tray.add(launchTrayIcon);
                    trayOk = true;
                } catch (Exception ignored) {
                    trayOk = false;
                }
            }
            if (trayOk) {
                setVisible(false);
            } else {
                // Fallback: keep a restore path when system tray is unavailable
                setVisible(true);
                setExtendedState(JFrame.ICONIFIED);
                setState(Frame.ICONIFIED);
            }
        };
        if (SwingUtilities.isEventDispatchThread()) r.run(); else SwingUtilities.invokeLater(r);
    }

    public synchronized void restoreFromMinecraftLaunch() {
        Runnable r = () -> {
            if (!isDisplayable()) return;
            setVisible(true);
            setExtendedState(getExtendedState() & ~JFrame.ICONIFIED);
            toFront();
            requestFocus();
            showPage("versions");
            if (launchTrayIcon != null && SystemTray.isSupported()) {
                try { SystemTray.getSystemTray().remove(launchTrayIcon); } catch (Exception ignored) { }
            }
        };
        if (SwingUtilities.isEventDispatchThread()) r.run(); else SwingUtilities.invokeLater(r);
    }

    private void updateLogo() {
        if (logoLabel != null) {
            logoLabel.setIcon(new ImageIcon(renderLogoIcon(42)));
        }
        setIconImages(java.util.List.of(renderLogoIcon(64), renderLogoIcon(128)));
    }

    private void updateThemeEffects() {
        if (matrixRainPanel == null) return;
        if ("matrix".equals(Theme.currentThemeId)) {
            matrixRainPanel.start();
        } else {
            matrixRainPanel.stop();
        }
    }

    private void updateSidebarAccount(JLabel label) {
        if (label == null) return;
        var acc = config.getSelectedAccount();
        label.setText(acc == null ? I18n.getLocale().get("nav.no_account") : acc.getUsername());
        label.setForeground(acc == null ? Theme.MUTED : Theme.TEXT);
    }

    private JLabel findSidebarAccountLabel(Container root) {
        for (Component c : root.getComponents()) {
            if (c instanceof JLabel l && "sidebarAccountName".equals(l.getName())) return l;
            if (c instanceof Container cc) {
                JLabel found = findSidebarAccountLabel(cc);
                if (found != null) return found;
            }
        }
        return null;
    }

    private java.util.List<Image> loadIcons() {
        java.util.List<Image> images = new java.util.ArrayList<>();
        // Try to render SVG via basic approach: load as text not supported by ImageIO.
        // We'll generate a raster icon from our embedded PNG-like approach by drawing.
        images.add(renderLogoIcon(64));
        images.add(renderLogoIcon(128));
        return images;
    }

    private Image renderLogoIcon(int size) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        // Theme-adaptive background
        Color c1 = Theme.ACCENT;
        Color c2 = Theme.ACCENT_2;
        g.setPaint(new GradientPaint(0, 0, c1, size, size, c2));
        g.fillRoundRect((int)(size*0.08), (int)(size*0.08), (int)(size*0.84), (int)(size*0.84), (int)(size*0.26), (int)(size*0.26));

        // soft highlight
        g.setColor(new Color(255,255,255,35));
        g.fillOval((int)(size*0.12), (int)(size*0.10), (int)(size*0.45), (int)(size*0.35));

        // Minecraft-like grass block (isometric) behind text
        int cx = (int)(size*0.50);
        int cy = (int)(size*0.56);
        int s = (int)(size*0.19);
        int h = (int)(s*0.52);
        int v = (int)(s*0.72);

        // shadow
        g.setColor(new Color(0,0,0,35));
        g.fillOval(cx - s, cy + v - (int)(s*0.15), s*2, (int)(s*0.55));

        Polygon top = new Polygon(new int[]{cx, cx+s, cx, cx-s}, new int[]{cy-h, cy, cy+h, cy}, 4);
        Polygon left = new Polygon(new int[]{cx-s, cx, cx, cx-s}, new int[]{cy, cy+h, cy+h+v, cy+v}, 4);
        Polygon right = new Polygon(new int[]{cx+s, cx, cx, cx+s}, new int[]{cy, cy+h, cy+h+v, cy+v}, 4);

        // grass top
        g.setColor(new Color(0x6A,0xC4,0x4A));
        g.fill(top);
        // dirt sides
        g.setColor(new Color(0x8A,0x5A,0x3A));
        g.fill(left);
        g.setColor(new Color(0x6F,0x45,0x2C));
        g.fill(right);

        // grass fringe on top edges
        g.setColor(new Color(0x7E,0xD9,0x5A));
        int fringe = Math.max(2, size/26);
        g.fillRect(cx - s + fringe/2, cy + h - fringe/2, fringe, fringe);
        g.fillRect(cx - s + fringe*2, cy + h - fringe, fringe, fringe);
        g.fillRect(cx + s - fringe*2, cy + h - fringe/2, fringe, fringe);

        // pixel-ish details (minimal)
        g.setColor(new Color(0,0,0,25));
        g.fillRect(cx - s/2, cy + h + v/3, Math.max(2, s/3), Math.max(2, s/4));
        g.setColor(new Color(120, 80, 50, 70));
        g.fillRect(cx + s/6, cy + h + v/2, Math.max(2, s/4), Math.max(2, s/4));

        // outline
        g.setColor(new Color(40, 30, 20, 50));
        g.setStroke(new BasicStroke(Math.max(1f, size*0.012f)));
        g.draw(top); g.draw(left); g.draw(right);
        g.drawLine(cx, cy+h, cx, cy+h+v);

        // "SelfMC" / "S" text
        String text = size >= 64 ? "SelfMC" : "S";
        Font font = new Font("SansSerif", Font.BOLD, size >= 96 ? (int)(size*0.17f) : size >= 64 ? (int)(size*0.19f) : (int)(size*0.34f));
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        int tx = (size - fm.stringWidth(text)) / 2;
        int ty = size >= 64 ? (int)(size*0.36) : (int)(size*0.43);

        // text shadow for readability
        g.setColor(new Color(0,0,0,70));
        g.drawString(text, tx+1, ty+2);
        g.setColor(new Color(255,255,255,245));
        g.drawString(text, tx, ty);

        // small cute sparkles
        g.setColor(new Color(255,255,255,180));
        g.fillOval((int)(size*0.72), (int)(size*0.20), Math.max(2,size/22), Math.max(2,size/22));
        g.setColor(new Color(255,255,255,120));
        g.fillOval((int)(size*0.78), (int)(size*0.30), Math.max(2,size/34), Math.max(2,size/34));

        g.dispose();
        return img;
    }

    public static ImageIcon loadNamedIcon(String iconName, int size) {
        // Self-contained programmatic icons (no external SVG renderer dependency).
        return new ImageIcon(renderNamedIcon(iconName, size));
    }

    private static Image renderNamedIcon(String resourcePath, int size) {
        // Programmatic icons matching our SVGs (keeps app self-contained, no SVG lib)
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(Theme.TEXT);
        BasicStroke st = new BasicStroke(Math.max(1.5f, size * 0.075f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        g.setStroke(st);
        float p = size * 0.16f;
        float w = size - p*2;
        float h = size - p*2;
        String n = resourcePath == null ? "" : resourcePath.toLowerCase();
        if (n.contains("logo")) {
            // mini minimalist logo
            g.setPaint(new GradientPaint(0, 0, new Color(0x7B6CFF), size, size, new Color(0x46D9A3)));
            g.fillRoundRect(0, 0, size, size, size/4, size/4);
            int cx = size/2; int cy = (int)(size*0.48); int s = (int)(size*0.21);
            int hh = (int)(s*0.52); int v = (int)(s*0.62);
            Polygon top = new Polygon(new int[]{cx,cx+s,cx,cx-s}, new int[]{cy-hh,cy,cy+hh,cy},4);
            Polygon left = new Polygon(new int[]{cx-s,cx,cx,cx-s}, new int[]{cy,cy+hh,cy+hh+v,cy+v},4);
            Polygon right = new Polygon(new int[]{cx+s,cx,cx,cx+s}, new int[]{cy,cy+hh,cy+hh+v,cy+v},4);
            g.setColor(new Color(0xEEF9F4)); g.fill(top);
            g.setColor(new Color(0x7E72F0)); g.fill(left);
            g.setColor(new Color(0x58D8A8)); g.fill(right);
            g.setColor(new Color(255,255,255,120));
            g.setStroke(new BasicStroke(Math.max(1f, size*0.03f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(top);
        } else if (n.contains("home")) {
            int x = (int)p, y=(int)p, ww=(int)w, hh=(int)h;
            g.drawPolyline(new int[]{x, x+ww/2, x+ww}, new int[]{y+hh/3, y, y+hh/3}, 3);
            g.drawRect(x+ww/6, y+hh/3, ww*2/3, hh*2/3);
            g.drawRect(x+ww/2-ww/10, y+hh/2, ww/5, hh/2);
        } else if (n.contains("accounts")) {
            int cx = (int)(p + w*0.35f);
            int cy = (int)(p + h*0.32f);
            int r = (int)(w*0.18f);
            g.drawOval(cx-r, cy-r, r*2, r*2);
            g.drawArc((int)p, (int)(p+h*0.55f), (int)(w*0.7f), (int)(h*0.6f), 0, 180);
            g.drawArc((int)(p+w*0.45f), (int)(p+h*0.2f), (int)(w*0.45f), (int)(h*0.35f), -60, 120);
        } else if (n.contains("versions")) {
            int x=(int)p, y=(int)p, ww=(int)w, hh=(int)h;
            Polygon top = new Polygon(new int[]{x+ww/2,x+ww,x+ww/2,x}, new int[]{y, y+hh/4, y+hh/2, y+hh/4},4);
            g.draw(top);
            g.drawLine(x, y+hh/4, x, y+hh*3/4);
            g.drawLine(x+ww, y+hh/4, x+ww, y+hh*3/4);
            g.drawLine(x+ww/2, y+hh/2, x+ww/2, y+hh);
            g.drawLine(x, y+hh*3/4, x+ww/2, y+hh);
            g.drawLine(x+ww, y+hh*3/4, x+ww/2, y+hh);
        } else if (n.contains("settings")) {
            int cx=size/2, cy=size/2, r=(int)(w*0.22f), R=(int)(w*0.42f);
            g.drawOval(cx-r, cy-r, r*2, r*2);
            for (int i=0;i<6;i++) {
                double a = Math.PI/3*i;
                int x1=(int)(cx+Math.cos(a)*r);
                int y1=(int)(cy+Math.sin(a)*r);
                int x2=(int)(cx+Math.cos(a)*R);
                int y2=(int)(cy+Math.sin(a)*R);
                g.drawLine(x1,y1,x2,y2);
            }
            g.drawOval(cx-R, cy-R, R*2, R*2);
        } else if (n.contains("play")) {
            g.setColor(new Color(0x5C,0xD6,0x8D));
            g.drawOval((int)p,(int)p,(int)w,(int)h);
            g.fillPolygon(new int[]{(int)(p+w*0.38f),(int)(p+w*0.72f),(int)(p+w*0.38f)}, new int[]{(int)(p+h*0.3f),(int)(p+h*0.5f),(int)(p+h*0.7f)},3);
        } else if (n.contains("plus")) {
            int cx=size/2, cy=size/2; int len=(int)(w*0.35f);
            g.drawLine(cx-len, cy, cx+len, cy);
            g.drawLine(cx, cy-len, cx, cy+len);
        } else if (n.contains("trash")) {
            int x=(int)p, y=(int)(p+h*0.2f), ww=(int)w, hh=(int)(h*0.75f);
            g.drawLine(x, y, x+ww, y);
            g.drawRect(x+ww/6, y, ww*2/3, hh);
            g.drawLine(x+ww/3, (int)p, x+ww*2/3, (int)p);
        } else if (n.contains("update")) {
            int cx=size/2, cy=size/2, r=(int)(w*0.42f);
            g.drawArc(cx-r, cy-r, r*2, r*2, 30, 300);
            // arrow
            int ax = (int)(cx + r*Math.cos(Math.toRadians(30)));
            int ay = (int)(cy - r*Math.sin(Math.toRadians(30)));
            g.drawLine(ax, ay, ax - (int)(w*0.18f), ay - (int)(h*0.05f));
            g.drawLine(ax, ay, ax - (int)(w*0.05f), ay + (int)(h*0.18f));
            g.drawLine(cx, (int)(p+h*0.25f), cx, (int)(p+h*0.62f));
            g.drawLine(cx-(int)(w*0.15f), (int)(p+h*0.48f), cx, (int)(p+h*0.62f));
            g.drawLine(cx+(int)(w*0.15f), (int)(p+h*0.48f), cx, (int)(p+h*0.62f));
        } else if (n.contains("chat") || n.contains("message")) {
            int x=(int)p, y=(int)p, ww=(int)w, hh=(int)(h*0.72f);
            g.drawRoundRect(x, y, ww, hh, 6, 6);
            int[] tx = {x + ww/4, x + ww/2, x + ww/3};
            int[] ty = {y+hh, y+hh, y+hh + (int)(h*0.22f)};
            g.drawPolyline(tx, ty, 3);
            g.drawLine(x + (int)(ww*0.25f), y + (int)(hh*0.35f), x + (int)(ww*0.75f), y + (int)(hh*0.35f));
            g.drawLine(x + (int)(ww*0.25f), y + (int)(hh*0.62f), x + (int)(ww*0.58f), y + (int)(hh*0.62f));
        } else {
            g.drawRoundRect((int)p,(int)p,(int)w,(int)h,6,6);
        }
        g.dispose();
        return img;
    }

    // Sidebar nav button
    static class NavButton extends JButton {
        private boolean active = false;
        private boolean locked = false;
        NavButton(String text, Icon icon) {
            super(text, icon);
            setHorizontalAlignment(SwingConstants.LEFT);
            setIconTextGap(12);
            setFont(Theme.font(14f));
            setForeground(Theme.TEXT);
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(new EmptyBorder(10, 14, 10, 14));
        }
        void setActive(boolean a) { this.active = a; repaint(); }
        void setLocked(boolean l) { this.locked = l; setForeground(l ? new Color(130, 136, 150) : Theme.TEXT); repaint(); }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (active) {
                g2.setColor(Theme.SIDEBAR_ACTIVE);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                g2.setColor(locked ? new Color(140, 145, 160) : Theme.ACCENT);
                g2.fillRoundRect(0, 8, 4, getHeight()-16, 4, 4);
            } else if (getModel().isRollover()) {
                g2.setColor(Theme.SIDEBAR_HOVER);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
            }
            if (locked && !active) {
                // subtle dim overlay
                g2.setColor(new Color(0,0,0,35));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }
}
