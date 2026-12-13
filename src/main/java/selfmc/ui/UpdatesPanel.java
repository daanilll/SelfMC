package selfmc.ui;

import selfmc.i18n.I18n;
import selfmc.model.AppConfig;
import selfmc.service.DownloadService;
import selfmc.service.UpdateService;
import selfmc.service.UpdateService.ReleaseInfo;
import selfmc.service.UpdateService.UpdateCheckResult;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.nio.file.Path;

public class UpdatesPanel extends JPanel {
    private final AppConfig config;
    private final UpdateService updateService = new UpdateService(new DownloadService());

    private final JLabel status = Theme.label(I18n.getLocale().get("updates.prompt"), 13f, Theme.MUTED);
    private final JPanel resultPanel = new JPanel();
    private final JCheckBox betaBox = new JCheckBox(I18n.getLocale().get("updates.beta_checkbox"));
    private final JProgressBar progress = new JProgressBar(0, 100);

    public UpdatesPanel(AppConfig config) {
        this.config = config;
        setOpaque(false);
        setLayout(new BorderLayout());
        setBorder(new EmptyBorder(28, 32, 24, 32));

        JPanel header = new JPanel();
        header.setOpaque(false);
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        JLabel title = Theme.title(I18n.getLocale().get("updates.title"), 28f);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel sub = Theme.label(I18n.getLocale().get("updates.subtitle"), 14f, Theme.MUTED);
        sub.setAlignmentX(Component.LEFT_ALIGNMENT);
        header.add(title); header.add(Box.createVerticalStrut(6)); header.add(sub);
        header.add(Box.createVerticalStrut(14));

        JPanel topCard = Theme.card();
        topCard.setLayout(new BoxLayout(topCard, BoxLayout.Y_AXIS));
        topCard.setBorder(new EmptyBorder(18, 20, 18, 20));
        topCard.setAlignmentX(Component.LEFT_ALIGNMENT);
        topCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 170));

        JLabel cur = Theme.label(I18n.getLocale().get("updates.current") + UpdateService.CURRENT_VERSION, 15f, Theme.TEXT);
        cur.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel repo = Theme.label(I18n.getLocale().get("updates.source") + UpdateService.REPO + "/releases", 12f, Theme.MUTED);
        repo.setAlignmentX(Component.LEFT_ALIGNMENT);

        betaBox.setOpaque(false);
        betaBox.setForeground(Theme.TEXT);
        betaBox.setFont(Theme.font(13f));
        betaBox.setFocusPainted(false);
        betaBox.setAlignmentX(Component.LEFT_ALIGNMENT);
        betaBox.setSelected(config.isCheckBetaUpdates());
        betaBox.addActionListener(e -> { config.setCheckBetaUpdates(betaBox.isSelected()); config.save(); });

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        actions.setOpaque(false);
        actions.setAlignmentX(Component.LEFT_ALIGNMENT);
        JButton checkBtn = Theme.primaryButton(I18n.getLocale().get("updates.check"));
        checkBtn.addActionListener(e -> checkUpdates());
        JButton openRepo = Theme.secondaryButton(I18n.getLocale().get("updates.open_releases"));
        openRepo.addActionListener(e -> openUrl("https://github.com/" + UpdateService.REPO + "/releases"));
        actions.add(checkBtn);
        actions.add(openRepo);

        topCard.add(cur);
        topCard.add(Box.createVerticalStrut(4));
        topCard.add(repo);
        topCard.add(Box.createVerticalStrut(10));
        topCard.add(betaBox);
        topCard.add(Box.createVerticalStrut(12));
        topCard.add(actions);

        header.add(topCard);
        header.add(Box.createVerticalStrut(10));
        progress.setVisible(false);
        progress.setStringPainted(true);
        progress.setForeground(Theme.ACCENT_2);
        progress.setBackground(Theme.INPUT);
        progress.setBorder(BorderFactory.createLineBorder(Theme.CARD_BORDER));
        progress.setMaximumSize(new Dimension(Integer.MAX_VALUE, 18));
        progress.setAlignmentX(Component.LEFT_ALIGNMENT);
        header.add(progress);
        header.add(Box.createVerticalStrut(6));
        status.setAlignmentX(Component.LEFT_ALIGNMENT);
        header.add(status);
        add(header, BorderLayout.NORTH);

        resultPanel.setOpaque(false);
        resultPanel.setLayout(new BoxLayout(resultPanel, BoxLayout.Y_AXIS));
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.setBorder(new EmptyBorder(16, 0, 0, 0));
        wrap.add(resultPanel, BorderLayout.NORTH);
        JScrollPane sp = new JScrollPane(wrap);
        Theme.styleScrollPane(sp);
        sp.setBorder(null);
        sp.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        add(sp, BorderLayout.CENTER);
    }

    private void checkUpdates() {
        status.setText(I18n.getLocale().get("updates.checking"));
        resultPanel.removeAll();
        resultPanel.revalidate(); resultPanel.repaint();
        Thread t = new Thread(() -> {
            UpdateCheckResult r = updateService.check();
            SwingUtilities.invokeLater(() -> renderResult(r));
        }, "selfmc-update-check");
        t.setDaemon(true);
        t.start();
    }

    private void renderResult(UpdateCheckResult r) {
        resultPanel.removeAll();
        ReleaseInfo updateToAnnounce = null;
        ReleaseInfo relevant = null;
        if (r.error != null) {
            status.setText(I18n.getLocale().get("updates.error") + r.error);
            resultPanel.add(infoBox(I18n.getLocale().get("updates.check_failed_title"), r.error + "\n\n" + I18n.getLocale().get("updates.check_failed_text"), Theme.DANGER));
        } else {
            status.setText(I18n.getLocale().get("updates.done"));
            if (r.latestStable == null && r.latestBeta == null) {
                resultPanel.add(infoBox(I18n.getLocale().get("updates.not_found_title"), I18n.getLocale().get("updates.not_found_text"), Theme.MUTED));
            }
            if (r.latestStable != null) {
                resultPanel.add(releaseCard(I18n.getLocale().get("updates.stable"), r.latestStable, false));
                resultPanel.add(Box.createVerticalStrut(10));
                relevant = r.latestStable;
                if (UpdateService.isUpdateAvailable(UpdateService.CURRENT_VERSION, r.latestStable.version)) {
                    updateToAnnounce = r.latestStable;
                }
            }
            if (betaBox.isSelected() && r.latestBeta != null) {
                resultPanel.add(releaseCard(I18n.getLocale().get("updates.beta"), r.latestBeta, true));
                resultPanel.add(Box.createVerticalStrut(10));
                if (relevant == null || UpdateService.compareVersions(r.latestBeta.version, relevant.version) > 0) {
                    relevant = r.latestBeta;
                }
                if (UpdateService.isUpdateAvailable(UpdateService.CURRENT_VERSION, r.latestBeta.version)) {
                    if (updateToAnnounce == null || UpdateService.compareVersions(r.latestBeta.version, updateToAnnounce.version) > 0) {
                        updateToAnnounce = r.latestBeta;
                    }
                }
            }
            if (!betaBox.isSelected()) {
                resultPanel.add(infoBox(I18n.getLocale().get("updates.hidden_beta_title"), I18n.getLocale().get("updates.hidden_beta_text"), Theme.ACCENT));
            }

            if (updateToAnnounce == null && relevant != null) {
                resultPanel.add(Box.createVerticalStrut(10), 0);
                resultPanel.add(infoBox(I18n.getLocale().get("updates.up_to_date_title"), I18n.getLocale().get("updates.up_to_date_text", UpdateService.CURRENT_VERSION, relevant.displayVersion()), Theme.ACCENT_2));
                status.setText(I18n.getLocale().get("updates.up_to_date_title"));
            }
        }
        resultPanel.revalidate(); resultPanel.repaint();

        if (updateToAnnounce != null) {
            ReleaseInfo rel = updateToAnnounce;
            boolean beta = rel.prerelease || UpdateService.isBetaTag(rel.tag);
            String msg = I18n.getLocale().get("updates.available_msg", (beta ? I18n.getLocale().get("updates.beta_word") : I18n.getLocale().get("updates.stable_word")), rel.displayVersion(), UpdateService.CURRENT_VERSION);
            int yn = JOptionPane.showConfirmDialog(this, msg, I18n.getLocale().get("updates.available_dialog_title"), JOptionPane.YES_NO_OPTION, JOptionPane.INFORMATION_MESSAGE);
            if (yn == JOptionPane.YES_OPTION) {
                downloadRelease(rel);
            }
        }
    }

    private JPanel releaseCard(String label, ReleaseInfo rel, boolean beta) {
        boolean newer = UpdateService.isUpdateAvailable(UpdateService.CURRENT_VERSION, rel.version);
        JPanel card = Theme.card();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBorder(new EmptyBorder(18, 20, 18, 20));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 220));

        JLabel t = Theme.title(label + ": " + rel.displayVersion() + (newer ? I18n.getLocale().get("updates.available_badge") : I18n.getLocale().get("updates.current_badge")), 16f);
        t.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel meta = Theme.label((beta ? "Pre-release" : "Release") + (rel.publishedAt != null ? " • " + rel.publishedAt : "") + (rel.assetName != null ? " • " + rel.assetName : I18n.getLocale().get("updates.asset_missing")), 12f, Theme.MUTED);
        meta.setAlignmentX(Component.LEFT_ALIGNMENT);

        JTextArea body = new JTextArea(rel.body == null || rel.body.isBlank() ? I18n.getLocale().get("updates.no_desc") : rel.body);
        body.setEditable(false); body.setOpaque(false); body.setLineWrap(true); body.setWrapStyleWord(true);
        body.setFont(Theme.font(13f)); body.setForeground(new Color(210, 218, 228));
        body.setBorder(new EmptyBorder(8,0,8,0));
        body.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.setMaximumSize(new Dimension(Integer.MAX_VALUE, 80));

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        actions.setOpaque(false);
        actions.setAlignmentX(Component.LEFT_ALIGNMENT);

        JButton download = Theme.primaryButton(I18n.getLocale().get("updates.download"));
        download.setEnabled(rel.assetUrl != null && !rel.assetUrl.isBlank());
        download.addActionListener(e -> downloadRelease(rel));
        actions.add(download);

        JButton page = Theme.secondaryButton(I18n.getLocale().get("updates.release_page"));
        page.setEnabled(rel.htmlUrl != null);
        page.addActionListener(e -> openUrl(rel.htmlUrl));
        actions.add(page);

        card.add(t);
        card.add(Box.createVerticalStrut(4));
        card.add(meta);
        card.add(Box.createVerticalStrut(6));
        card.add(body);
        card.add(actions);
        return card;
    }

    private JPanel infoBox(String title, String text, Color accent) {
        JPanel card = Theme.card();
        card.setLayout(new BorderLayout());
        card.setBorder(new EmptyBorder(16, 18, 16, 18));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 140));
        JLabel t = Theme.title(title, 15f);
        JTextArea a = new JTextArea(text);
        a.setEditable(false); a.setOpaque(false); a.setLineWrap(true); a.setWrapStyleWord(true);
        a.setFont(Theme.font(13f)); a.setForeground(Theme.MUTED);
        JPanel inner = new JPanel();
        inner.setOpaque(false); inner.setLayout(new BoxLayout(inner, BoxLayout.Y_AXIS));
        t.setAlignmentX(Component.LEFT_ALIGNMENT); a.setAlignmentX(Component.LEFT_ALIGNMENT);
        inner.add(t); inner.add(Box.createVerticalStrut(6)); inner.add(a);
        card.add(inner, BorderLayout.CENTER);
        return card;
    }

    private void downloadRelease(ReleaseInfo rel) {
        if (rel.assetUrl == null) return;
        Path target = updateService.defaultDownloadPath(rel.assetName);
        boolean beta = rel.prerelease || UpdateService.isBetaTag(rel.tag);
        progress.setVisible(true);
        progress.setValue(0);
        status.setText(I18n.getLocale().get("updates.download") + " • " + rel.assetName + "...");
        Thread t = new Thread(() -> {
            try {
                new DownloadService().downloadToFile(rel.assetUrl, target, p -> {
                    int pct = (int) Math.round(p * 100);
                    SwingUtilities.invokeLater(() -> { progress.setValue(pct); progress.setString(pct + "%"); });
                });
                SwingUtilities.invokeLater(() -> {
                    progress.setValue(100);
                    progress.setString("100%");
                    status.setText(I18n.getLocale().get("updates.downloaded_status") + target);
                    showInstallOptions(target, beta);
                });
            } catch (Exception e) {
                SwingUtilities.invokeLater(() -> {
                    progress.setVisible(false);
                    status.setText(I18n.getLocale().get("updates.download_error") + e.getMessage());
                    JOptionPane.showMessageDialog(this, I18n.getLocale().get("updates.download_error") + "\n" + e.getMessage(), "SelfMC", JOptionPane.ERROR_MESSAGE);
                });
            }
        }, "selfmc-update-download");
        t.setDaemon(true);
        t.start();
    }

    private void showInstallOptions(Path pkg, boolean beta) {
        int choice = JOptionPane.showConfirmDialog(this,
                I18n.getLocale().get("updates.install_prompt", pkg) + (beta ? I18n.getLocale().get("updates.install_prompt_beta") : ""),
                I18n.getLocale().get("updates.install_title"), JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (choice == JOptionPane.YES_OPTION) {
            installWithPacman(pkg, beta);
        } else {
            status.setText(I18n.getLocale().get("updates.install_not_done") + pkg);
        }
    }

    private void installWithPacman(Path pkg, boolean beta) {
        if (beta) {
            int w1 = JOptionPane.showConfirmDialog(this,
                    I18n.getLocale().get("updates.beta_warn1"),
                    I18n.getLocale().get("updates.beta_warn1_title"), JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (w1 != JOptionPane.YES_OPTION) return;
            int w2 = JOptionPane.showConfirmDialog(this,
                    I18n.getLocale().get("updates.beta_warn2"),
                    I18n.getLocale().get("updates.beta_warn2_title"), JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (w2 != JOptionPane.YES_OPTION) return;
        }
        new Thread(() -> {
            try {
                ProcessBuilder pb = new ProcessBuilder("pkexec", "pacman", "-U", "--noconfirm", pkg.toAbsolutePath().toString());
                pb.redirectErrorStream(true);
                Process p = pb.start();
                String out = new String(p.getInputStream().readAllBytes());
                int code = p.waitFor();
                SwingUtilities.invokeLater(() -> {
                    if (code == 0) {
                        JOptionPane.showMessageDialog(this, I18n.getLocale().get("updates.installed_ok"), "SelfMC", JOptionPane.INFORMATION_MESSAGE);
                    } else {
                        JOptionPane.showMessageDialog(this, I18n.getLocale().get("updates.install_failed", code, tail(out), pkg), "SelfMC", JOptionPane.WARNING_MESSAGE);
                    }
                });
            } catch (Exception e) {
                SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this,
                        I18n.getLocale().get("updates.pkexec_fail") + e.getMessage() + "\n\nsudo pacman -U \"" + pkg + "\"",
                        "SelfMC", JOptionPane.WARNING_MESSAGE));
            }
        }, "selfmc-update-install").start();
    }

    private String tail(String s) {
        if (s == null) return "";
        if (s.length() <= 800) return s;
        return s.substring(s.length() - 800);
    }

    private void openUrl(String url) {
        if (url == null || url.isBlank()) return;
        String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
        boolean unixLike = os.contains("linux") || os.contains("nix") || os.contains("nux") || os.contains("bsd") || os.contains("sunos");
        try {
            if (unixLike) {
                for (String cmd : new String[]{"xdg-open","kde-open","gio","firefox","google-chrome-stable","google-chrome","chromium"}) {
                    try {
                        ProcessBuilder pb = "gio".equals(cmd) ? new ProcessBuilder("gio","open",url) : new ProcessBuilder(cmd, url);
                        pb.start();
                        return;
                    } catch (Throwable ignored) {}
                }
            } else if (os.contains("mac")) {
                try { new ProcessBuilder("open", url).start(); return; } catch (Throwable ignored) {}
            } else if (os.contains("win")) {
                try { new ProcessBuilder("cmd","/c","start","",url).start(); return; } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}
        // Fallback: show copyable link
        JTextArea area = new JTextArea(url, 3, 50);
        area.setLineWrap(true); area.setWrapStyleWord(true); area.setEditable(false);
        Object[] options = {"Скопировать ссылку / Copy link", "OK"};
        int choice = JOptionPane.showOptionDialog(this, new Object[]{I18n.getLocale().get("updates.link_fail"), new JScrollPane(area)},
                "SelfMC", JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE, null, options, options[0]);
        if (choice == 0) {
            try { Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new java.awt.datatransfer.StringSelection(url), null); } catch (Exception ignored) {}
        }
    }
}
