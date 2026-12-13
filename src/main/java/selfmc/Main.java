package selfmc;

import selfmc.i18n.I18n;
import selfmc.model.AppConfig;
import selfmc.ui.MainFrame;
import selfmc.ui.Theme;
import selfmc.util.FileUtil;
import selfmc.util.OsUtil;

import javax.swing.*;

public class Main {

    public static void applyUiDefaults() {
        UIManager.put("Panel.background", Theme.BG);
        UIManager.put("OptionPane.background", Theme.CARD);
        UIManager.put("OptionPane.messageForeground", Theme.TEXT);
        UIManager.put("Panel.foreground", Theme.TEXT);
        UIManager.put("Label.foreground", Theme.TEXT);
        UIManager.put("Button.background", new java.awt.Color(50, 55, 72));
        UIManager.put("Button.foreground", Theme.TEXT);
        UIManager.put("TextField.background", Theme.INPUT);
        UIManager.put("TextField.foreground", Theme.TEXT);
        UIManager.put("ComboBox.background", Theme.INPUT);
        UIManager.put("ComboBox.foreground", Theme.TEXT);
        UIManager.put("Spinner.background", Theme.INPUT);
        UIManager.put("Spinner.foreground", Theme.TEXT);
        UIManager.put("CheckBox.background", Theme.BG);
        UIManager.put("CheckBox.foreground", Theme.TEXT);
        UIManager.put("ScrollPane.background", Theme.BG);
        UIManager.put("Viewport.background", Theme.BG);
        UIManager.put("ToolTip.background", Theme.CARD);
        UIManager.put("ToolTip.foreground", Theme.TEXT);
    }

    public static void main(String[] args) {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");
        // Better font rendering on Linux
        System.setProperty("sun.java2d.uiScale.enabled", "true");

        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {}

        // Theme will be applied after config load (defaults are fine for now).

        try {
            FileUtil.ensureDir(OsUtil.getAppDir());
            FileUtil.ensureDir(OsUtil.getAppDir().resolve("cache"));
        } catch (Exception e) {
            System.err.println("Could not create app dir: " + e.getMessage());
        }

        SwingUtilities.invokeLater(() -> {
            AppConfig config = AppConfig.load();
            I18n.setLocaleById(config.getLanguage());
            Theme.applyProfile(Theme.getProfile(config.getThemeId()));
            applyUiDefaults();
            MainFrame frame = new MainFrame(config);
            frame.setVisible(true);
        });
    }
}
