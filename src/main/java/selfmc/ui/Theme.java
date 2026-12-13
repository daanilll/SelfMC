package selfmc.ui;

import selfmc.i18n.I18n;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

public final class Theme {
    private Theme() {}

    public static Color BG = new Color(0x15, 0x18, 0x21);
    public static Color SIDEBAR = new Color(0x11, 0x14, 0x1C);
    public static Color SIDEBAR_HOVER = new Color(0x1E, 0x23, 0x31);
    public static Color SIDEBAR_ACTIVE = new Color(0x2A, 0x2F, 0x45);
    public static Color CARD = new Color(0x1C, 0x20, 0x30);
    public static Color CARD_HOVER = new Color(0x23, 0x28, 0x3A);
    public static Color CARD_BORDER = new Color(0x2E, 0x35, 0x48);
    public static Color ACCENT = new Color(0x7C, 0x6C, 0xF0);
    public static Color ACCENT_2 = new Color(0x4F, 0xD6, 0xA3);
    public static Color TEXT = new Color(0xE8, 0xEC, 0xF3);
    public static Color MUTED = new Color(0x9A, 0xA3, 0xB2);
    public static Color DANGER = new Color(0xE0, 0x6C, 0x75);
    public static Color GREEN = new Color(0x5C, 0xD6, 0x8D);
    public static Color INPUT = new Color(0x16, 0x19, 0x24);
    public static Color SCROLL = new Color(0x3A, 0x42, 0x58);

    public static String currentThemeId = "violet";

    public static class ThemeProfile {
        public final String id;
        private final String nameKey;
        private final String descKey;
        public final Color bg, sidebar, sidebarHover, sidebarActive, card, cardHover, cardBorder, accent, accent2, text, muted, input, scroll;
        public ThemeProfile(String id, String nameKey, String descKey,
                            Color bg, Color sidebar, Color sidebarHover, Color sidebarActive,
                            Color card, Color cardHover, Color cardBorder,
                            Color accent, Color accent2, Color text, Color muted, Color input, Color scroll) {
            this.id=id; this.nameKey=nameKey; this.descKey=descKey;
            this.bg=bg; this.sidebar=sidebar; this.sidebarHover=sidebarHover; this.sidebarActive=sidebarActive;
            this.card=card; this.cardHover=cardHover; this.cardBorder=cardBorder;
            this.accent=accent; this.accent2=accent2; this.text=text; this.muted=muted; this.input=input; this.scroll=scroll;
        }
        public String name() { return I18n.getLocale().get(nameKey); }
        public String description() { return I18n.getLocale().get(descKey); }
    }

    public static final java.util.List<ThemeProfile> THEMES = java.util.List.of(
            new ThemeProfile("violet", "theme.violet.name", "theme.violet.desc",
                    new Color(0x15,0x18,0x21), new Color(0x11,0x14,0x1C), new Color(0x1E,0x23,0x31), new Color(0x2A,0x2F,0x45),
                    new Color(0x1C,0x20,0x30), new Color(0x23,0x28,0x3A), new Color(0x2E,0x35,0x48),
                    new Color(0x7C,0x6C,0xF0), new Color(0x4F,0xD6,0xA3), new Color(0xE8,0xEC,0xF3), new Color(0x9A,0xA3,0xB2),
                    new Color(0x16,0x19,0x24), new Color(0x3A,0x42,0x58)),
            new ThemeProfile("emerald", "theme.emerald.name", "theme.emerald.desc",
                    new Color(0x12,0x1A,0x17), new Color(0x0E,0x16,0x13), new Color(0x1A,0x2A,0x22), new Color(0x1F,0x3A,0x2D),
                    new Color(0x17,0x24,0x1F), new Color(0x1E,0x30,0x28), new Color(0x2A,0x45,0x38),
                    new Color(0x34,0xD3,0x99), new Color(0x7C,0xE7,0xA8), new Color(0xE8,0xF5,0xEE), new Color(0x93,0xB3,0xA2),
                    new Color(0x12,0x1D,0x18), new Color(0x35,0x5A,0x48)),
            new ThemeProfile("ocean", "theme.ocean.name", "theme.ocean.desc",
                    new Color(0x10,0x18,0x24), new Color(0x0C,0x13,0x1D), new Color(0x18,0x26,0x38), new Color(0x1D,0x33,0x4D),
                    new Color(0x15,0x20,0x30), new Color(0x1C,0x2B,0x40), new Color(0x2A,0x3F,0x5C),
                    new Color(0x4D,0xA3,0xFF), new Color(0x5C,0xE1,0xE6), new Color(0xE8,0xF1,0xFA), new Color(0x96,0xA9,0xC2),
                    new Color(0x12,0x1B,0x2A), new Color(0x35,0x4F,0x73)),
            new ThemeProfile("sunset", "theme.sunset.name", "theme.sunset.desc",
                    new Color(0x1C,0x16,0x14), new Color(0x18,0x12,0x10), new Color(0x2A,0x20,0x1C), new Color(0x3A,0x28,0x20),
                    new Color(0x24,0x1C,0x19), new Color(0x30,0x25,0x20), new Color(0x4A,0x38,0x2E),
                    new Color(0xF0,0xA0,0x5A), new Color(0xFF,0xCC,0x7A), new Color(0xF7,0xF0,0xE8), new Color(0xC0,0xA8,0x96),
                    new Color(0x1E,0x17,0x14), new Color(0x5A,0x44,0x36)),
            new ThemeProfile("rose", "theme.rose.name", "theme.rose.desc",
                    new Color(0x1A,0x14,0x1C), new Color(0x15,0x10,0x17), new Color(0x28,0x1E,0x2C), new Color(0x38,0x24,0x3E),
                    new Color(0x22,0x1A,0x26), new Color(0x2D,0x22,0x33), new Color(0x4A,0x35,0x52),
                    new Color(0xF0,0x6C, 0xB0), new Color(0xB0,0x7C,0xFF), new Color(0xF8,0xEC,0xF5), new Color(0xC0,0xA0,0xBE),
                    new Color(0x1C,0x15,0x20), new Color(0x5A,0x3E,0x62)),
            new ThemeProfile("matrix", "theme.matrix.name", "theme.matrix.desc",
                    new Color(0x06,0x10,0x08), new Color(0x04,0x0C,0x06), new Color(0x0E,0x22,0x12), new Color(0x12,0x2E,0x18),
                    new Color(0x0A,0x18,0x0D), new Color(0x10,0x24,0x14), new Color(0x1E,0x4A,0x28),
                    new Color(0x00,0xE6,0x76), new Color(0x7C,0xFF, 0x7C), new Color(0xD8,0xFF,0xE2), new Color(0x7F,0xB8,0x8E),
                    new Color(0x08,0x14,0x0A), new Color(0x1E,0x5A,0x30))
    );

    public static ThemeProfile getProfile(String id) {
        for (ThemeProfile p : THEMES) if (p.id.equals(id)) return p;
        return THEMES.get(0);
    }

    public static void applyProfile(ThemeProfile p) {
        currentThemeId = p.id;
        BG=p.bg; SIDEBAR=p.sidebar; SIDEBAR_HOVER=p.sidebarHover; SIDEBAR_ACTIVE=p.sidebarActive;
        CARD=p.card; CARD_HOVER=p.cardHover; CARD_BORDER=p.cardBorder;
        ACCENT=p.accent; ACCENT_2=p.accent2; TEXT=p.text; MUTED=p.muted; INPUT=p.input; SCROLL=p.scroll;
    }

    private static javax.swing.Timer themeTimer;

    public static void animateTo(ThemeProfile p, JComponent root) {
        if (themeTimer != null && themeTimer.isRunning()) {
            themeTimer.stop();
        }
        final Color sBG=BG,sSB=SIDEBAR,sSH=SIDEBAR_HOVER,sSA=SIDEBAR_ACTIVE,sC=CARD,sCH=CARD_HOVER,sCB=CARD_BORDER,sA=ACCENT,sA2=ACCENT_2,sT=TEXT,sM=MUTED,sI=INPUT,sS=SCROLL;
        final int steps = 20;
        final int[] i = {0};
        javax.swing.Timer timer = new javax.swing.Timer(20, null);
        themeTimer = timer;
        timer.addActionListener(e -> {
            i[0]++;
            float t = Math.min(1f, i[0] / (float) steps);
            // ease out
            t = 1f - (1f - t) * (1f - t);
            BG=mix(sBG,p.bg,t); SIDEBAR=mix(sSB,p.sidebar,t); SIDEBAR_HOVER=mix(sSH,p.sidebarHover,t); SIDEBAR_ACTIVE=mix(sSA,p.sidebarActive,t);
            CARD=mix(sC,p.card,t); CARD_HOVER=mix(sCH,p.cardHover,t); CARD_BORDER=mix(sCB,p.cardBorder,t);
            ACCENT=mix(sA,p.accent,t); ACCENT_2=mix(sA2,p.accent2,t); TEXT=mix(sT,p.text,t); MUTED=mix(sM,p.muted,t); INPUT=mix(sI,p.input,t); SCROLL=mix(sS,p.scroll,t);
            currentThemeId = p.id;
            if (root != null) { applyToTree(root); root.repaint(); }
            if (i[0] >= steps) { ((javax.swing.Timer)e.getSource()).stop(); applyProfile(p); if (root!=null) { applyToTree(root); root.repaint(); } }
        });
        timer.start();
    }

    private static Color mix(Color a, Color b, float t) {
        float inv = 1f - t;
        return new Color(
                clamp(Math.round(a.getRed()*inv + b.getRed()*t)),
                clamp(Math.round(a.getGreen()*inv + b.getGreen()*t)),
                clamp(Math.round(a.getBlue()*inv + b.getBlue()*t)));
    }
    private static int clamp(int v) { return Math.max(0, Math.min(255, v)); }

    public static void applyToTree(Component c) {
        if (c == null) return;
        // update known backgrounds to keep consistent
        if (c instanceof JScrollPane sp) { sp.getViewport().setBackground(BG); sp.setBackground(BG); }
        if (c instanceof JTextArea ta) {
            Color bg = ta.getBackground();
            // only update our dark log/text areas (heuristic)
            if (bg != null && bg.getRed() < 60 && bg.getGreen() < 60 && bg.getBlue() < 80) {
                ta.setBackground(new Color(Math.max(10, BG.getRed()-8), Math.max(10, BG.getGreen()-8), Math.max(10, BG.getBlue()-8)));
                ta.setForeground(TEXT);
            }
        }
        if (c instanceof javax.swing.JViewport vp) { vp.setBackground(BG); }
        if (c instanceof Container cont) {
            for (Component child : cont.getComponents()) applyToTree(child);
        }
    }

    public static Font font(float size) {
        // Prefer a clean sans font
        String[] prefs = {"DejaVu Sans", "Noto Sans", "SansSerif", "Arial"};
        for (String name : prefs) {
            Font f = new Font(name, Font.PLAIN, Math.round(size));
            if (!"Dialog".equalsIgnoreCase(f.getFamily()) || name.equals("SansSerif")) return f.deriveFont(size);
        }
        return new Font("SansSerif", Font.PLAIN, Math.round(size));
    }

    public static Font bold(float size) { return font(size).deriveFont(Font.BOLD); }

    public static void styleScrollPane(JScrollPane sp) {
        sp.setBorder(null);
        sp.getViewport().setBackground(BG);
        sp.setBackground(BG);
        sp.getVerticalScrollBar().setUnitIncrement(16);
        sp.getVerticalScrollBar().setPreferredSize(new Dimension(10, 0));
        sp.getHorizontalScrollBar().setPreferredSize(new Dimension(0, 10));
        sp.getVerticalScrollBar().setUI(new FlatScrollBarUI());
        sp.getHorizontalScrollBar().setUI(new FlatScrollBarUI());
    }

    public static JButton primaryButton(String text) {
        JButton b = new JButton(text) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color bg = !isEnabled() ? new Color(70, 75, 95) : getModel().isPressed() ? ACCENT.darker() : getModel().isRollover() ? brighten(ACCENT, 1.1f) : ACCENT;
                g2.setColor(bg);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        styleButtonBase(b);
        b.setForeground(Color.WHITE);
        return b;
    }

    public static JButton secondaryButton(String text) {
        JButton b = new JButton(text) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color bg = getModel().isPressed() ? new Color(55, 60, 80) : getModel().isRollover() ? new Color(50, 56, 74) : new Color(40, 45, 62);
                g2.setColor(bg);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
                g2.setColor(new Color(70, 78, 100));
                g2.drawRoundRect(0, 0, getWidth()-1, getHeight()-1, 14, 14);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        styleButtonBase(b);
        b.setForeground(TEXT);
        return b;
    }

    public static JButton dangerButton(String text) {
        JButton b = new JButton(text) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color bg = getModel().isPressed() ? DANGER.darker() : getModel().isRollover() ? brighten(DANGER, 1.05f) : new Color(90, 45, 52);
                g2.setColor(bg);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        styleButtonBase(b);
        b.setForeground(Color.WHITE);
        return b;
    }

    private static void styleButtonBase(JButton b) {
        b.setFont(bold(13f));
        b.setFocusPainted(false);
        b.setBorderPainted(false);
        b.setContentAreaFilled(false);
        b.setOpaque(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setBorder(new EmptyBorder(10, 18, 10, 18));
    }

    public static JTextField textField() {
        JTextField f = new JTextField() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getBackground());
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                g2.setColor(isFocusOwner() ? ACCENT : new Color(60, 68, 88));
                g2.drawRoundRect(0, 0, getWidth()-1, getHeight()-1, 12, 12);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        f.setOpaque(false);
        f.setBackground(INPUT);
        f.setForeground(TEXT);
        f.setCaretColor(TEXT);
        f.setFont(font(14f));
        f.setBorder(new EmptyBorder(10, 14, 10, 14));
        return f;
    }

    public static JLabel label(String text, float size, Color color) {
        JLabel l = new JLabel(text);
        l.setFont(font(size));
        l.setForeground(color);
        return l;
    }

    public static JLabel title(String text, float size) {
        JLabel l = new JLabel(text);
        l.setFont(bold(size));
        l.setForeground(TEXT);
        return l;
    }

    public static JPanel card() {
        JPanel p = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(CARD);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 18, 18);
                g2.setColor(CARD_BORDER);
                g2.drawRoundRect(0, 0, getWidth()-1, getHeight()-1, 18, 18);
                g2.dispose();
            }
        };
        p.setOpaque(false);
        return p;
    }

    public static Color brighten(Color c, float factor) {
        return new Color(
                Math.min(255, (int)(c.getRed() * factor)),
                Math.min(255, (int)(c.getGreen() * factor)),
                Math.min(255, (int)(c.getBlue() * factor)),
                c.getAlpha());
    }

    // Minimal flat scrollbar UI
    public static class FlatScrollBarUI extends javax.swing.plaf.basic.BasicScrollBarUI {
        @Override protected void configureScrollBarColors() {
            this.thumbColor = SCROLL;
            this.trackColor = new Color(0,0,0,0);
        }
        @Override protected JButton createDecreaseButton(int orientation) { return zero(); }
        @Override protected JButton createIncreaseButton(int orientation) { return zero(); }
        private JButton zero() {
            JButton b = new JButton();
            b.setPreferredSize(new Dimension(0,0));
            b.setMinimumSize(new Dimension(0,0));
            b.setMaximumSize(new Dimension(0,0));
            return b;
        }
        @Override protected void paintTrack(Graphics g, JComponent c, Rectangle trackBounds) {
            // no track
        }
        @Override protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
            if (r.isEmpty() || !scrollbar.isEnabled()) return;
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(new Color(SCROLL.getRed(), SCROLL.getGreen(), SCROLL.getBlue(), 180));
            int arc = 8;
            g2.fillRoundRect(r.x + 2, r.y + 2, Math.max(4, r.width - 4), Math.max(4, r.height - 4), arc, arc);
            g2.dispose();
        }
    }
}
