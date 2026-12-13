package selfmc.ui;

import selfmc.i18n.I18n;
import selfmc.model.AppConfig;
import selfmc.cloud.AuthService;
import selfmc.cloud.CloudConfig;
import selfmc.cloud.CloudSyncService;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.io.File;

public class SettingsPanel extends JPanel {
    private final AppConfig config;
    private final Runnable onChange;
    private final AuthService authService;
    private final CloudSyncService cloudSyncService;

    private final JTextField javaPathField = Theme.textField();
    private final JTextField gameDirField = Theme.textField();
    private final JSpinner memorySpinner = new JSpinner(new SpinnerNumberModel(2048, 512, 32768, 256));
    private final JCheckBox snapshotsBox = new JCheckBox(I18n.getLocale().get("settings.show_snapshots"));
    private final JCheckBox oldBox = new JCheckBox(I18n.getLocale().get("settings.show_old"));
    private final JCheckBox closeBox = new JCheckBox(I18n.getLocale().get("settings.close_on_launch"));
    private final JComboBox<I18n.Locale> langCombo = new JComboBox<>(I18n.getAvailableLocalesArray());

    private javax.swing.Timer themeRefreshTimer;
    private final JLabel googleStatusLabel = Theme.label("", 13f, Theme.MUTED);
    private final JLabel googleEmailLabel = Theme.label("", 14f, Theme.TEXT);
    private final JButton googleLoginBtn = Theme.primaryButton(I18n.getLocale().get("settings.google_sign_in"));
    private final JButton googleLogoutBtn = Theme.secondaryButton(I18n.getLocale().get("settings.google_sign_out"));

    public SettingsPanel(AppConfig config, Runnable onChange, AuthService authService, CloudSyncService cloudSyncService) {
        this.config = config;
        this.onChange = onChange;
        this.authService = authService;
        this.cloudSyncService = cloudSyncService;
        setOpaque(false);
        setLayout(new BorderLayout());
        setBorder(new EmptyBorder(28, 32, 24, 32));

        JPanel header = new JPanel();
        header.setOpaque(false);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        JLabel title = Theme.title(I18n.getLocale().get("settings.title"), 28f);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel sub = Theme.label(I18n.getLocale().get("settings.subtitle"), 14f, Theme.MUTED);
        sub.setAlignmentX(Component.LEFT_ALIGNMENT);
        header.add(title);
        header.add(Box.createVerticalStrut(6));
        header.add(sub);
        add(header, BorderLayout.NORTH);

        JPanel form = new JPanel();
        form.setOpaque(false);
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.setBorder(new EmptyBorder(20, 0, 0, 0));

        form.add(section(I18n.getLocale().get("settings.game_folder")));
        form.add(Box.createVerticalStrut(8));
        form.add(rowWithBrowse(gameDirField, I18n.getLocale().get("settings.game_folder_hint"), true));
        form.add(Box.createVerticalStrut(18));

        form.add(section(I18n.getLocale().get("settings.java")));
        form.add(Box.createVerticalStrut(8));
        form.add(rowWithBrowse(javaPathField, I18n.getLocale().get("settings.java_hint"), false));
        form.add(Box.createVerticalStrut(18));

        form.add(section(I18n.getLocale().get("settings.ram")));
        form.add(Box.createVerticalStrut(8));
        styleSpinner(memorySpinner);
        JPanel memRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        memRow.setOpaque(false);
        memRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        memRow.add(memorySpinner);
        memRow.add(Theme.label(I18n.getLocale().get("settings.ram_hint"), 13f, Theme.MUTED));
        form.add(memRow);
        form.add(Box.createVerticalStrut(18));

        form.add(section(I18n.getLocale().get("settings.catalog")));
        form.add(Box.createVerticalStrut(8));
        styleCheck(snapshotsBox);
        styleCheck(oldBox);
        styleCheck(closeBox);
        snapshotsBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        oldBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        closeBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        form.add(snapshotsBox);
        form.add(Box.createVerticalStrut(6));
        form.add(oldBox);
        form.add(Box.createVerticalStrut(6));
        form.add(closeBox);

        form.add(Box.createVerticalStrut(18));

        form.add(section(I18n.getLocale().get("settings.language")));
        form.add(Box.createVerticalStrut(8));
        JLabel langHint = Theme.label(I18n.getLocale().get("settings.language_hint"), 12f, Theme.MUTED);
        langHint.setAlignmentX(Component.LEFT_ALIGNMENT);
        form.add(langHint);
        form.add(Box.createVerticalStrut(8));
        styleLangCombo();
        JPanel langRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        langRow.setOpaque(false);
        langRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        langRow.add(langCombo);
        form.add(langRow);

        form.add(Box.createVerticalStrut(18));

        form.add(section(I18n.getLocale().get("settings.theme")));
        form.add(Box.createVerticalStrut(8));
        JLabel themeHint = Theme.label(I18n.getLocale().get("settings.theme_hint"), 12f, Theme.MUTED);
        themeHint.setAlignmentX(Component.LEFT_ALIGNMENT);
        form.add(themeHint);
        form.add(Box.createVerticalStrut(10));
        JPanel themes = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 10));
        themes.setOpaque(false);
        themes.setAlignmentX(Component.LEFT_ALIGNMENT);
        for (Theme.ThemeProfile p : Theme.THEMES) {
            themes.add(themeCard(p));
        }
        form.add(themes);

        form.add(Box.createVerticalStrut(18));
        form.add(section(I18n.getLocale().get("settings.google_account")));
        form.add(Box.createVerticalStrut(8));
        JLabel gHint = Theme.label(I18n.getLocale().get("settings.google_hint"), 12f, Theme.MUTED);
        gHint.setAlignmentX(Component.LEFT_ALIGNMENT);
        form.add(gHint);
        form.add(Box.createVerticalStrut(10));
        JPanel gCard = Theme.card();
        gCard.setLayout(new BoxLayout(gCard, BoxLayout.Y_AXIS));
        gCard.setBorder(new EmptyBorder(14, 16, 14, 16));
        gCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        gCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 140));
        googleEmailLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        googleStatusLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        gCard.add(googleEmailLabel);
        gCard.add(Box.createVerticalStrut(4));
        gCard.add(googleStatusLabel);
        gCard.add(Box.createVerticalStrut(10));
        JPanel gBtns = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        gBtns.setOpaque(false);
        gBtns.setAlignmentX(Component.LEFT_ALIGNMENT);
        googleLoginBtn.addActionListener(e -> doGoogleSignIn());
        googleLogoutBtn.addActionListener(e -> doGoogleSignOut());
        gBtns.add(googleLoginBtn);
        gBtns.add(googleLogoutBtn);
        gCard.add(gBtns);
        form.add(gCard);

        form.add(Box.createVerticalStrut(24));

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        actions.setOpaque(false);
        actions.setAlignmentX(Component.LEFT_ALIGNMENT);
        JButton save = Theme.primaryButton(I18n.getLocale().get("settings.save"));
        save.addActionListener(e -> save());
        JButton reset = Theme.secondaryButton(I18n.getLocale().get("settings.reset"));
        reset.addActionListener(e -> {
            javaPathField.setText("");
            gameDirField.setText("");
            memorySpinner.setValue(2048);
            save();
        });
        JButton openDir = Theme.secondaryButton(I18n.getLocale().get("settings.open_game_folder"));
        openDir.addActionListener(e -> openGameDir());
        actions.add(save);
        actions.add(reset);
        actions.add(openDir);
        form.add(actions);

        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.add(form, BorderLayout.NORTH);

        JScrollPane sp = new JScrollPane(wrap);
        Theme.styleScrollPane(sp);
        sp.setBorder(null);
        sp.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        add(sp, BorderLayout.CENTER);

        refresh();
    }

    private void styleLangCombo() {
        langCombo.setFont(Theme.font(14f));
        langCombo.setBackground(Theme.INPUT);
        langCombo.setForeground(Theme.TEXT);
        langCombo.setMaximumSize(new Dimension(260, 40));
        langCombo.setPreferredSize(new Dimension(260, 40));
        langCombo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value instanceof I18n.Locale l) setText(l.name());
                setBackground(isSelected ? Theme.ACCENT : Theme.INPUT);
                setForeground(Theme.TEXT);
                return this;
            }
        });
    }

    private JLabel section(String text) {
        JLabel l = Theme.title(text, 16f);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    private JPanel rowWithBrowse(JTextField field, String hint, boolean directory) {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel row = new JPanel(new BorderLayout(10, 0));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        row.add(field, BorderLayout.CENTER);
        JButton browse = Theme.secondaryButton(I18n.getLocale().get("settings.browse"));
        browse.addActionListener(e -> {
            JFileChooser fc = new JFileChooser();
            fc.setFileSelectionMode(directory ? JFileChooser.DIRECTORIES_ONLY : JFileChooser.FILES_ONLY);
            String cur = field.getText();
            if (cur != null && !cur.isBlank()) fc.setCurrentDirectory(new File(cur.trim()));
            if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                field.setText(fc.getSelectedFile().getAbsolutePath());
            }
        });
        row.add(browse, BorderLayout.EAST);

        JLabel hintLabel = Theme.label(hint, 12f, Theme.MUTED);
        hintLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        p.add(row);
        p.add(Box.createVerticalStrut(4));
        p.add(hintLabel);
        return p;
    }

    private void styleSpinner(JSpinner spinner) {
        spinner.setFont(Theme.font(14f));
        spinner.setPreferredSize(new Dimension(140, 40));
        spinner.setMaximumSize(new Dimension(140, 40));
        JComponent editor = spinner.getEditor();
        if (editor instanceof JSpinner.DefaultEditor de) {
            de.getTextField().setBackground(Theme.INPUT);
            de.getTextField().setForeground(Theme.TEXT);
            de.getTextField().setCaretColor(Theme.TEXT);
            de.getTextField().setBorder(new EmptyBorder(6, 8, 6, 8));
        }
        spinner.setBorder(BorderFactory.createLineBorder(Theme.CARD_BORDER));
    }

    private void styleCheck(JCheckBox cb) {
        cb.setOpaque(false);
        cb.setForeground(Theme.TEXT);
        cb.setFont(Theme.font(14f));
        cb.setFocusPainted(false);
    }

    private JPanel themeCard(Theme.ThemeProfile p) {
        JPanel card = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                boolean sel = p.id.equals(Theme.currentThemeId);
                g2.setColor(sel ? Theme.SIDEBAR_ACTIVE : Theme.CARD);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 16, 16);
                g2.setColor(sel ? p.accent : Theme.CARD_BORDER);
                g2.setStroke(new BasicStroke(sel ? 2f : 1f));
                g2.drawRoundRect(1, 1, getWidth()-2, getHeight()-2, 16, 16);
                int x = 14, y = 14;
                g2.setColor(p.bg); g2.fillRoundRect(x, y, 34, 34, 8, 8);
                g2.setColor(p.accent); g2.fillRoundRect(x+40, y, 18, 34, 8, 8);
                g2.setColor(p.accent2); g2.fillRoundRect(x+62, y, 18, 34, 8, 8);
                g2.dispose();
            }
        };
        card.setOpaque(false);
        card.setLayout(new BorderLayout());
        card.setPreferredSize(new Dimension(190, 110));
        card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        card.setBorder(new EmptyBorder(56, 14, 10, 14));

        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new BoxLayout(text, BoxLayout.Y_AXIS));
        JLabel name = new JLabel(p.name());
        name.setFont(Theme.bold(13f));
        name.setForeground(Theme.TEXT);
        JLabel desc = new JLabel("<html><span style='font-size:10px'>" + p.description() + "</span></html>");
        desc.setFont(Theme.font(11f));
        desc.setForeground(Theme.MUTED);
        text.add(name);
        text.add(Box.createVerticalStrut(3));
        text.add(desc);
        card.add(text, BorderLayout.CENTER);

        card.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                config.setThemeId(p.id);
                config.save();
                JRootPane root = SwingUtilities.getRootPane(SettingsPanel.this);
                Theme.animateTo(p, root);
                if (themeRefreshTimer != null && themeRefreshTimer.isRunning()) themeRefreshTimer.stop();
                themeRefreshTimer = new javax.swing.Timer(450, ev -> {
                    onChange.run();
                    if (root != null) SwingUtilities.updateComponentTreeUI(root);
                    ((javax.swing.Timer)ev.getSource()).stop();
                });
                themeRefreshTimer.setRepeats(false);
                themeRefreshTimer.start();
                repaint();
                if (card.getParent() != null) card.getParent().repaint();
            }
            @Override public void mouseEntered(java.awt.event.MouseEvent e) { card.setBorder(new EmptyBorder(54, 14, 12, 14)); card.repaint(); }
            @Override public void mouseExited(java.awt.event.MouseEvent e) { card.setBorder(new EmptyBorder(56, 14, 10, 14)); card.repaint(); }
        });
        return card;
    }

    public void refresh() {
        javaPathField.setText(config.getJavaPath() == null ? "" : config.getJavaPath());
        gameDirField.setText(config.getGameDir() == null ? "" : config.getGameDir());
        memorySpinner.setValue(config.getMemoryMb());
        snapshotsBox.setSelected(config.isShowSnapshots());
        oldBox.setSelected(config.isShowOld());
        closeBox.setSelected(config.isCloseOnLaunch());
        langCombo.setSelectedItem(I18n.getLocaleById(config.getLanguage()).orElseGet(I18n::getLocale));
        refreshGoogleStatus();
    }

    public void refreshGoogleStatus() {
        if (authService == null) return;
        boolean logged = authService.isLoggedIn();
        if (logged) {
            AuthService.AuthSession s = authService.getSession();
            String email = s.email == null || s.email.isBlank() ? I18n.getLocale().get("settings.google_no_email") : s.email;
            String name = s.displayName == null ? "" : s.displayName.trim();
            googleEmailLabel.setText(name.isEmpty() ? email : (name + " (" + email + ")"));
            String code = cloudSyncService == null ? "" : cloudSyncService.myFriendCode();
            String status = I18n.getLocale().get("settings.google_signed_in");
            if (code != null && !code.isBlank()) status += "  •  " + I18n.getLocale().get("settings.google_friend_code", code);
            googleStatusLabel.setText(status);
            googleStatusLabel.setForeground(new Color(120, 210, 140));
        } else {
            googleEmailLabel.setText(I18n.getLocale().get("settings.google_not_signed"));
            googleStatusLabel.setText(CloudConfig.isConfigured() ? I18n.getLocale().get("settings.google_not_signed_hint") : I18n.getLocale().get("settings.google_not_configured"));
            googleStatusLabel.setForeground(Theme.MUTED);
        }
        googleLoginBtn.setVisible(!logged);
        googleLogoutBtn.setVisible(logged);
    }

    private void doGoogleSignIn() {
        if (authService == null) return;
        if (!CloudConfig.isConfigured()) {
            CloudConfig.saveTemplateIfMissing();
            JOptionPane.showMessageDialog(this, I18n.getLocale().get("settings.google_config_missing", CloudConfig.path().toString()),
                    "Google", JOptionPane.WARNING_MESSAGE);
            return;
        }
        googleLoginBtn.setEnabled(false);
        googleStatusLabel.setText(I18n.getLocale().get("settings.google_signing_in"));
        new Thread(() -> {
            try {
                AuthService.AuthSession s = authService.signInWithGoogle();
                // best-effort: sync local nicks to cloud
                try { if (cloudSyncService != null) cloudSyncService.syncLocalAccountsToCloud(config); } catch (Exception ignored) {}
                SwingUtilities.invokeLater(() -> {
                    googleLoginBtn.setEnabled(true);
                    refreshGoogleStatus();
                    onChange.run();
                    JOptionPane.showMessageDialog(this, I18n.getLocale().get("settings.google_signed_in_as", s.email == null ? s.uid : s.email),
                            "Google", JOptionPane.INFORMATION_MESSAGE);
                });
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> {
                    googleLoginBtn.setEnabled(true);
                    refreshGoogleStatus();
                    JOptionPane.showMessageDialog(this, I18n.getLocale().get("settings.google_sign_in_failed", String.valueOf(ex.getMessage())),
                            "Google", JOptionPane.WARNING_MESSAGE);
                });
            }
        }, "selfmc-google-signin").start();
    }

    private void doGoogleSignOut() {
        if (authService == null) return;
        int ok = JOptionPane.showConfirmDialog(this, I18n.getLocale().get("settings.google_sign_out_confirm"),
                "Google", JOptionPane.YES_NO_OPTION);
        if (ok == JOptionPane.YES_OPTION) {
            authService.logout();
            refreshGoogleStatus();
            onChange.run();
        }
    }

    private void save() {
        I18n.Locale selectedLang = (I18n.Locale) langCombo.getSelectedItem();
        String newLangId = selectedLang == null ? "ru_RU" : selectedLang.id();
        boolean langChanged = !newLangId.equalsIgnoreCase(config.getLanguage());

        config.setJavaPath(emptyToNull(javaPathField.getText()));
        config.setGameDir(emptyToNull(gameDirField.getText()));
        config.setMemoryMb((Integer) memorySpinner.getValue());
        config.setShowSnapshots(snapshotsBox.isSelected());
        config.setShowOld(oldBox.isSelected());
        config.setCloseOnLaunch(closeBox.isSelected());
        config.setLanguage(newLangId);
        config.save();

        if (langChanged) {
            I18n.setLocaleById(newLangId);
            // Rebuild the whole frame so all panels pick up the new language.
            Window w = SwingUtilities.getWindowAncestor(this);
            Point loc = w != null ? w.getLocation() : null;
            Dimension size = w != null ? w.getSize() : null;
            if (w instanceof JFrame frame) {
                frame.dispose();
            }
            MainFrame newFrame = new MainFrame(config);
            if (loc != null) newFrame.setLocation(loc);
            if (size != null) newFrame.setSize(size);
            newFrame.showPage("settings");
            newFrame.setVisible(true);
            JOptionPane.showMessageDialog(newFrame, I18n.getLocale().get("settings.saved"), "SelfMC", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        onChange.run();
        JOptionPane.showMessageDialog(this, I18n.getLocale().get("settings.saved"), "SelfMC", JOptionPane.INFORMATION_MESSAGE);
    }

    private void openGameDir() {
        try {
            File dir = config.resolveGameDir().toFile();
            dir.mkdirs();
            Desktop.getDesktop().open(dir);
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, I18n.getLocale().get("settings.open_folder_error") + e.getMessage());
        }
    }

    private String emptyToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }
}
