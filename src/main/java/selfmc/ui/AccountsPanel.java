package selfmc.ui;

import selfmc.cloud.AuthService;
import selfmc.cloud.CloudSyncService;
import selfmc.i18n.I18n;
import selfmc.model.Account;
import selfmc.model.AppConfig;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

public class AccountsPanel extends JPanel {
    private final AppConfig config;
    private final Runnable onChange;
    private final AuthService authService;
    private final CloudSyncService cloudSyncService;
    private final JPanel listPanel = new JPanel();

    public AccountsPanel(AppConfig config, Runnable onChange, AuthService authService, CloudSyncService cloudSyncService) {
        this.config = config;
        this.onChange = onChange;
        this.authService = authService;
        this.cloudSyncService = cloudSyncService;
        setOpaque(false);
        setLayout(new BorderLayout());
        setBorder(new EmptyBorder(28, 32, 24, 32));

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        JLabel title = Theme.title(I18n.getLocale().get("accounts.title"), 28f);
        JLabel sub = Theme.label(I18n.getLocale().get("accounts.subtitle"), 14f, Theme.MUTED);
        JPanel titles = new JPanel();
        titles.setOpaque(false);
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        sub.setAlignmentX(Component.LEFT_ALIGNMENT);
        titles.add(title);
        titles.add(Box.createVerticalStrut(6));
        titles.add(sub);
        header.add(titles, BorderLayout.CENTER);

        JButton addBtn = Theme.primaryButton(I18n.getLocale().get("accounts.add"));
        addBtn.addActionListener(e -> showAddDialog());
        JPanel btnWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        btnWrap.setOpaque(false);
        btnWrap.add(addBtn);
        header.add(btnWrap, BorderLayout.EAST);

        add(header, BorderLayout.NORTH);

        listPanel.setOpaque(false);
        listPanel.setLayout(new BoxLayout(listPanel, BoxLayout.Y_AXIS));

        JPanel listWrap = new JPanel(new BorderLayout());
        listWrap.setOpaque(false);
        listWrap.setBorder(new EmptyBorder(20, 0, 0, 0));
        listWrap.add(listPanel, BorderLayout.NORTH);

        JScrollPane sp = new JScrollPane(listWrap);
        Theme.styleScrollPane(sp);
        sp.setBorder(null);
        sp.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        add(sp, BorderLayout.CENTER);

        refresh();
    }

    public void refresh() {
        listPanel.removeAll();
        if (config.getAccounts().isEmpty()) {
            JPanel empty = Theme.card();
            empty.setLayout(new BoxLayout(empty, BoxLayout.Y_AXIS));
            empty.setBorder(new EmptyBorder(30, 28, 30, 28));
            empty.setAlignmentX(Component.LEFT_ALIGNMENT);
            empty.setMaximumSize(new Dimension(Integer.MAX_VALUE, 160));
            JLabel icon = Theme.label("👤", 28f, Theme.MUTED);
            icon.setAlignmentX(Component.LEFT_ALIGNMENT);
            JLabel t = Theme.title(I18n.getLocale().get("accounts.empty_title"), 18f);
            t.setAlignmentX(Component.LEFT_ALIGNMENT);
            JLabel s = Theme.label(I18n.getLocale().get("accounts.empty_text"), 14f, Theme.MUTED);
            s.setAlignmentX(Component.LEFT_ALIGNMENT);
            empty.add(icon);
            empty.add(Box.createVerticalStrut(10));
            empty.add(t);
            empty.add(Box.createVerticalStrut(6));
            empty.add(s);
            listPanel.add(empty);
        } else {
            for (Account a : config.getAccounts()) {
                listPanel.add(accountRow(a));
                listPanel.add(Box.createVerticalStrut(10));
            }
        }
        listPanel.revalidate();
        listPanel.repaint();
    }

    private JPanel accountRow(Account a) {
        boolean selected = a.getId() != null && a.getId().equals(config.getSelectedAccountId());
        JPanel row = new JPanel(new BorderLayout(14, 0)) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(selected ? new Color(45, 52, 78) : Theme.CARD);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 16, 16);
                g2.setColor(selected ? Theme.ACCENT : Theme.CARD_BORDER);
                g2.drawRoundRect(0, 0, getWidth()-1, getHeight()-1, 16, 16);
                g2.dispose();
            }
        };
        row.setOpaque(false);
        row.setBorder(new EmptyBorder(16, 18, 16, 18));
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 84));

        String uname = (a.getUsername() == null || a.getUsername().isBlank()) ? "?" : a.getUsername().trim();
        String initial = uname.substring(0, 1).toUpperCase();
        JLabel avatar = new JLabel(initial, SwingConstants.CENTER) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(124, 108, 240, 60));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        avatar.setOpaque(false);
        avatar.setForeground(Theme.ACCENT);
        avatar.setFont(Theme.bold(18f));
        avatar.setPreferredSize(new Dimension(44, 44));

        JPanel info = new JPanel();
        info.setOpaque(false);
        info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));
        JLabel name = Theme.title(a.getUsername(), 16f);
        name.setAlignmentX(Component.LEFT_ALIGNMENT);
        String details = a.getTypeLabel() + " • UUID: " + shortUuid(a.getUuid());
        if (selected) details += "  •  " + I18n.getLocale().get("accounts.active");
        JLabel meta = Theme.label(details, 12f, selected ? new Color(180, 210, 255) : Theme.MUTED);
        meta.setAlignmentX(Component.LEFT_ALIGNMENT);
        info.add(name);
        info.add(Box.createVerticalStrut(4));
        info.add(meta);

        JPanel left = new JPanel(new BorderLayout(14, 0));
        left.setOpaque(false);
        left.add(avatar, BorderLayout.WEST);
        left.add(info, BorderLayout.CENTER);
        row.add(left, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        if (!selected) {
            JButton select = Theme.secondaryButton(I18n.getLocale().get("accounts.select"));
            select.addActionListener(e -> {
                config.selectAccount(a.getId());
                refresh();
                onChange.run();
            });
            actions.add(select);
        } else {
            JLabel active = Theme.label(I18n.getLocale().get("accounts.selected"), 13f, Theme.ACCENT_2);
            active.setBorder(new EmptyBorder(10, 10, 10, 10));
            actions.add(active);
        }
        JButton delete = Theme.dangerButton(I18n.getLocale().get("accounts.delete"));
        delete.addActionListener(e -> {
            int ok = JOptionPane.showConfirmDialog(this, I18n.getLocale().get("accounts.delete_confirm", a.getUsername()),
                    I18n.getLocale().get("accounts.confirm_title"), JOptionPane.YES_NO_OPTION);
            if (ok == JOptionPane.YES_OPTION) {
                String nick = a.getUsername();
                config.removeAccount(a.getId());
                refresh();
                onChange.run();
                // best-effort cloud unbind when logged in
                if (cloudSyncService != null && cloudSyncService.isAvailable()) {
                    new Thread(() -> {
                        try { cloudSyncService.unbindNickname(nick); } catch (Exception ignored) {}
                    }, "selfmc-cloud-unbind").start();
                }
            }
        });
        actions.add(delete);
        row.add(actions, BorderLayout.EAST);

        return row;
    }

    private String shortUuid(String uuid) {
        if (uuid == null) return "-";
        String u = uuid.replace("-", "");
        if (u.length() <= 12) return u;
        return u.substring(0, 8) + "..." + u.substring(u.length() - 4);
    }

    private void showAddDialog() {
        JTextField nameField = Theme.textField();
        nameField.setColumns(20);

        JPanel panel = new JPanel();
        panel.setBackground(Theme.CARD);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(new EmptyBorder(10, 10, 10, 10));
        JLabel lbl = Theme.label(I18n.getLocale().get("accounts.nickname_prompt"), 13f, Theme.TEXT);
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        nameField.setAlignmentX(Component.LEFT_ALIGNMENT);
        nameField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        panel.add(lbl);
        panel.add(Box.createVerticalStrut(8));
        panel.add(nameField);

        int res = JOptionPane.showConfirmDialog(this, panel, I18n.getLocale().get("accounts.new_title"),
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (res == JOptionPane.OK_OPTION) {
            String name = nameField.getText() == null ? "" : nameField.getText().trim();
            if (!name.matches("[A-Za-z0-9_]{3,16}")) {
                JOptionPane.showMessageDialog(this,
                        I18n.getLocale().get("accounts.invalid_name"),
                        I18n.getLocale().get("accounts.invalid_name_title"), JOptionPane.WARNING_MESSAGE);
                return;
            }
            for (Account a : config.getAccounts()) {
                if (a.getUsername().equalsIgnoreCase(name)) {
                    JOptionPane.showMessageDialog(this, I18n.getLocale().get("accounts.duplicate"), I18n.getLocale().get("accounts.duplicate_title"), JOptionPane.WARNING_MESSAGE);
                    return;
                }
            }
            // If logged into Google, bind nickname in cloud first (enforces uniqueness + max 3)
            if (cloudSyncService != null && cloudSyncService.isAvailable()) {
                final String nick = name;
                JDialog busy = new JDialog(SwingUtilities.getWindowAncestor(this), I18n.getLocale().get("cloud.checking_nick"), Dialog.ModalityType.APPLICATION_MODAL);
                JLabel bl = Theme.label(I18n.getLocale().get("cloud.checking_nick"), 13f, Theme.TEXT);
                bl.setBorder(new EmptyBorder(16, 20, 16, 20));
                busy.getContentPane().add(bl);
                busy.pack();
                busy.setLocationRelativeTo(this);
                new Thread(() -> {
                    try {
                        CloudSyncService.BindResult r = cloudSyncService.bindNickname(nick);
                        SwingUtilities.invokeLater(() -> {
                            busy.dispose();
                            if (!r.ok) {
                                JOptionPane.showMessageDialog(this, r.message, I18n.getLocale().get("cloud.error_title"), JOptionPane.WARNING_MESSAGE);
                                return;
                            }
                            config.addAccount(Account.offline(nick));
                            refresh();
                            onChange.run();
                        });
                    } catch (Exception ex) {
                        SwingUtilities.invokeLater(() -> {
                            busy.dispose();
                            JOptionPane.showMessageDialog(this, I18n.getLocale().get("cloud.bind_failed", String.valueOf(ex.getMessage())),
                                    I18n.getLocale().get("cloud.error_title"), JOptionPane.WARNING_MESSAGE);
                        });
                    }
                }, "selfmc-cloud-bind").start();
                busy.setVisible(true);
            } else {
                config.addAccount(Account.offline(name));
                refresh();
                onChange.run();
            }
        }
    }
}
