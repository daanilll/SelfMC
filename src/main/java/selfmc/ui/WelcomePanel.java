package selfmc.ui;

import selfmc.i18n.I18n;
import selfmc.model.AppConfig;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

public class WelcomePanel extends JPanel {
    public WelcomePanel(AppConfig config) {
        setOpaque(false);
        setLayout(new BorderLayout());

        JPanel content = new JPanel();
        content.setOpaque(false);
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setBorder(new EmptyBorder(28, 32, 32, 32));

        content.add(buildHero());
        content.add(Box.createVerticalStrut(24));
        content.add(sectionTitle(I18n.getLocale().get("welcome.what_title")));
        content.add(Box.createVerticalStrut(10));
        content.add(infoCard(I18n.getLocale().get("welcome.what_text"), Theme.ACCENT));

        content.add(Box.createVerticalStrut(22));
        content.add(sectionTitle(I18n.getLocale().get("welcome.how_title")));
        content.add(Box.createVerticalStrut(10));

        content.add(stepCard("1", I18n.getLocale().get("welcome.step1_title"), I18n.getLocale().get("welcome.step1_text"), new Color(0x7C, 0x6C, 0xF0)));
        content.add(Box.createVerticalStrut(10));
        content.add(stepCard("2", I18n.getLocale().get("welcome.step2_title"), I18n.getLocale().get("welcome.step2_text"), new Color(0x4F, 0xD6, 0xA3)));
        content.add(Box.createVerticalStrut(10));
        content.add(stepCard("3", I18n.getLocale().get("welcome.step3_title"), I18n.getLocale().get("welcome.step3_text"), new Color(0x6B, 0xA8, 0xFF)));
        content.add(Box.createVerticalStrut(10));
        content.add(stepCard("4", I18n.getLocale().get("welcome.step4_title"), I18n.getLocale().get("welcome.step4_text"), new Color(0xF0, 0xB8, 0x6C)));

        content.add(Box.createVerticalStrut(22));
        content.add(sectionTitle(I18n.getLocale().get("welcome.tips_title")));
        content.add(Box.createVerticalStrut(10));
        content.add(infoCard(I18n.getLocale().get("welcome.tips_text"), Theme.ACCENT_2));

        content.add(Box.createVerticalStrut(24));
        JPanel hint = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        hint.setOpaque(false);
        JLabel hintLabel = Theme.label(I18n.getLocale().get("welcome.footer_tip"), 13f, Theme.MUTED);
        hint.add(hintLabel);
        hint.setAlignmentX(Component.LEFT_ALIGNMENT);
        content.add(hint);

        JScrollPane sp = new JScrollPane(content);
        Theme.styleScrollPane(sp);
        sp.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        sp.getVerticalScrollBar().setUnitIncrement(18);
        add(sp, BorderLayout.CENTER);
    }

    private JComponent buildHero() {
        JPanel hero = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                GradientPaint gp = new GradientPaint(0, 0, new Color(0x2A, 0x24, 0x56),
                        getWidth(), getHeight(), new Color(0x1E, 0x6B, 0x5A));
                g2.setPaint(gp);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 28, 28);
                g2.setColor(new Color(124, 92, 252, 60));
                g2.fillOval(getWidth() - 320, -40, 360, 260);
                g2.setColor(new Color(52, 211, 163, 45));
                g2.fillOval(120, getHeight() - 160, 300, 220);
                g2.setColor(new Color(255,255,255,180));
                int[][] stars = {{60,50},{140,90},{240,45},{420,70},{560,40},{690,80},{820,55},{890,110},{330,120},{760,130}};
                for (int[] s : stars) { g2.fillOval(s[0], s[1], 3, 3); }
                drawBlock(g2, getWidth() - 260, getHeight() - 170, 46);
                drawBlock(g2, getWidth() - 170, getHeight() - 130, 30);
                drawBlock(g2, getWidth() - 340, getHeight() - 120, 26);
                g2.dispose();
            }
        };
        hero.setOpaque(false);
        hero.setLayout(new BoxLayout(hero, BoxLayout.Y_AXIS));
        hero.setBorder(new EmptyBorder(40, 40, 36, 40));
        hero.setAlignmentX(Component.LEFT_ALIGNMENT);
        hero.setMaximumSize(new Dimension(Integer.MAX_VALUE, 280));
        hero.setPreferredSize(new Dimension(800, 280));

        JLabel title = new JLabel("SelfMC");
        title.setFont(Theme.bold(52f));
        title.setForeground(Color.WHITE);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel subtitle = new JLabel(I18n.getLocale().get("welcome.brand_sub"));
        subtitle.setFont(Theme.font(20f));
        subtitle.setForeground(new Color(220, 230, 255));
        subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel desc = new JLabel(I18n.getLocale().get("welcome.brand_sub2"));
        desc.setFont(Theme.font(14f));
        desc.setForeground(new Color(190, 210, 210));
        desc.setAlignmentX(Component.LEFT_ALIGNMENT);

        hero.add(title);
        hero.add(Box.createVerticalStrut(8));
        hero.add(subtitle);
        hero.add(Box.createVerticalStrut(16));
        hero.add(desc);
        return hero;
    }

    private void drawBlock(Graphics2D g2, int x, int y, int s) {
        int h = (int)(s * 0.5);
        int v = (int)(s * 0.62);
        Polygon top = new Polygon(new int[]{x, x+s, x, x-s}, new int[]{y-h, y, y+h, y}, 4);
        Polygon left = new Polygon(new int[]{x-s, x, x, x-s}, new int[]{y, y+h, y+h+v, y+v}, 4);
        Polygon right = new Polygon(new int[]{x+s, x, x, x+s}, new int[]{y, y+h, y+h+v, y+v}, 4);
        g2.setColor(new Color(0xA7, 0xF3, 0xD0)); g2.fill(top);
        g2.setColor(new Color(0x7C, 0x6C, 0xF0, 230)); g2.fill(left);
        g2.setColor(new Color(0x4F, 0xD6, 0xA3, 230)); g2.fill(right);
        g2.setColor(new Color(255,255,255,60));
        g2.draw(top);
    }

    private JLabel sectionTitle(String text) {
        JLabel l = Theme.title(text, 22f);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    private JPanel infoCard(String text, Color accent) {
        JPanel card = Theme.card();
        card.setLayout(new BorderLayout(14, 0));
        card.setBorder(new EmptyBorder(18, 20, 18, 20));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));

        JPanel stripe = new JPanel();
        stripe.setBackground(accent);
        stripe.setPreferredSize(new Dimension(4, 10));
        stripe.setOpaque(true);
        JPanel stripeWrap = new JPanel(new BorderLayout());
        stripeWrap.setOpaque(false);
        stripeWrap.add(stripe, BorderLayout.CENTER);
        stripeWrap.setBorder(new EmptyBorder(2,0,2,0));

        JTextArea area = new JTextArea(text);
        area.setEditable(false);
        area.setOpaque(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setFont(Theme.font(14f));
        area.setForeground(new Color(220, 226, 236));
        area.setBorder(null);

        card.add(stripeWrap, BorderLayout.WEST);
        card.add(area, BorderLayout.CENTER);
        return card;
    }

    private JPanel stepCard(String num, String title, String text, Color color) {
        JPanel card = Theme.card();
        card.setLayout(new BorderLayout(16, 0));
        card.setBorder(new EmptyBorder(18, 18, 18, 20));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, Integer.MAX_VALUE));

        JLabel badge = new JLabel(num, SwingConstants.CENTER) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 40));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                g2.setColor(color);
                g2.drawRoundRect(0, 0, getWidth()-1, getHeight()-1, 12, 12);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        badge.setOpaque(false);
        badge.setForeground(color);
        badge.setFont(Theme.bold(16f));
        badge.setPreferredSize(new Dimension(40, 40));

        JPanel badgeWrap = new JPanel(new BorderLayout());
        badgeWrap.setOpaque(false);
        badgeWrap.add(badge, BorderLayout.NORTH);

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        JLabel t = Theme.title(title, 16f);
        t.setAlignmentX(Component.LEFT_ALIGNMENT);
        JTextArea area = new JTextArea(text);
        area.setEditable(false);
        area.setOpaque(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setFont(Theme.font(13.5f));
        area.setForeground(new Color(200, 208, 220));
        area.setBorder(null);
        area.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(t);
        body.add(Box.createVerticalStrut(6));
        body.add(area);

        card.add(badgeWrap, BorderLayout.WEST);
        card.add(body, BorderLayout.CENTER);
        return card;
    }
}
