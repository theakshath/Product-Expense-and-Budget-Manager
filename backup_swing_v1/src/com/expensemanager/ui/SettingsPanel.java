package com.expensemanager.ui;

import com.expensemanager.manager.BackupManager;
import com.expensemanager.manager.SettingsManager;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.IOException;
import java.nio.file.Path;

/**
 * Redesigned Settings screen supporting Light/Dark theme, Currency, Date Format,
 * User Name, and JSON Backup & Restore.
 */
public class SettingsPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private final SettingsManager settingsManager;
    private final Runnable onRestoreReload;

    private JTextField userNameField;
    private JComboBox<String> currencyCombo;
    private JComboBox<String> themeCombo;
    private JComboBox<String> dateFormatCombo;
    private JLabel dataPathLabel;

    private static final String[][] CURRENCIES = {
            {"INR", "\u20B9", "INR (\u20B9) - Indian Rupee"},
            {"USD", "$", "USD ($) - US Dollar"},
            {"EUR", "\u20AC", "EUR (\u20AC) - Euro"},
            {"GBP", "\u00A3", "GBP (\u00A3) - British Pound"},
            {"JPY", "\u00A5", "JPY (\u00A5) - Japanese Yen"}
    };

    private static final String[] DATE_FORMATS = {
            "yyyy-MM-dd",
            "dd/MM/yyyy",
            "MM/dd/yyyy",
            "dd MMM yyyy"
    };

    public SettingsPanel(SettingsManager settingsManager, Runnable onRestoreReload) {
        this.settingsManager = settingsManager;
        this.onRestoreReload = onRestoreReload;

        setLayout(new BorderLayout());
        setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));
        setBackground(ThemePalette.contentBg());

        buildUI();
        refresh();
    }

    private void buildUI() {
        JPanel grid = new JPanel(new GridBagLayout());
        grid.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.BOTH;
        gbc.gridy = 0;
        gbc.weighty = 1.0;

        // Left Card: Preferences
        RoundedPanel prefCard = new RoundedPanel(new BorderLayout(16, 18));
        prefCard.setBackground(ThemePalette.cardBg());
        prefCard.setAccentColor(ThemePalette.PRIMARY);
        prefCard.setBorder(BorderFactory.createEmptyBorder(22, 24, 22, 24));

        JLabel prefTitle = new JLabel("Display & Personal Preferences");
        prefTitle.setFont(ThemePalette.FONT_SUBTITLE);
        prefTitle.setForeground(ThemePalette.textPrimary());
        prefCard.add(prefTitle, BorderLayout.NORTH);

        JPanel form = new JPanel();
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.setOpaque(false);

        userNameField = new JTextField();
        userNameField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        userNameField.setAlignmentX(LEFT_ALIGNMENT);

        currencyCombo = new JComboBox<>();
        for (String[] c : CURRENCIES) currencyCombo.addItem(c[2]);
        currencyCombo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        currencyCombo.setAlignmentX(LEFT_ALIGNMENT);

        themeCombo = new JComboBox<>(new String[]{"Light", "Dark"});
        themeCombo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        themeCombo.setAlignmentX(LEFT_ALIGNMENT);

        dateFormatCombo = new JComboBox<>(DATE_FORMATS);
        dateFormatCombo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        dateFormatCombo.setAlignmentX(LEFT_ALIGNMENT);

        addField(form, "Display Name", userNameField);
        addField(form, "Default Currency", currencyCombo);
        addField(form, "Application Theme", themeCombo);
        addField(form, "Date Display Format", dateFormatCombo);
        prefCard.add(form, BorderLayout.CENTER);

        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        btnRow.setOpaque(false);
        RoundedButton saveBtn = new RoundedButton("Save Preferences", ThemePalette.PRIMARY, Color.WHITE);
        saveBtn.addActionListener(e -> saveSettings());
        btnRow.add(saveBtn);
        prefCard.add(btnRow, BorderLayout.SOUTH);

        // Right Card: Backup, Restore & System Info
        RoundedPanel storageCard = new RoundedPanel(new BorderLayout(16, 18));
        storageCard.setBackground(ThemePalette.cardBg());
        storageCard.setAccentColor(ThemePalette.BUDGET_PURPLE);
        storageCard.setBorder(BorderFactory.createEmptyBorder(22, 24, 22, 24));

        JLabel storTitle = new JLabel("JSON Backup, Restore & Storage");
        storTitle.setFont(ThemePalette.FONT_SUBTITLE);
        storTitle.setForeground(ThemePalette.textPrimary());
        storageCard.add(storTitle, BorderLayout.NORTH);

        JPanel infoBody = new JPanel();
        infoBody.setLayout(new BoxLayout(infoBody, BoxLayout.Y_AXIS));
        infoBody.setOpaque(false);

        infoBody.add(createBoldLabel("Data Directory Path"));
        infoBody.add(Box.createVerticalStrut(4));
        dataPathLabel = new JLabel();
        dataPathLabel.setFont(ThemePalette.FONT_SMALL);
        dataPathLabel.setForeground(ThemePalette.textSecondary());
        infoBody.add(dataPathLabel);
        infoBody.add(Box.createVerticalStrut(16));

        infoBody.add(createBoldLabel("Managed JSON Files"));
        infoBody.add(Box.createVerticalStrut(4));
        JLabel filesLbl = new JLabel("transactions.json, budgets.json, categories.json, settings.json,");
        filesLbl.setFont(ThemePalette.FONT_SMALL);
        filesLbl.setForeground(ThemePalette.textSecondary());
        JLabel filesLbl2 = new JLabel("savings_goals.json, recurring_transactions.json, bill_reminders.json");
        filesLbl2.setFont(ThemePalette.FONT_SMALL);
        filesLbl2.setForeground(ThemePalette.textSecondary());
        infoBody.add(filesLbl);
        infoBody.add(filesLbl2);
        infoBody.add(Box.createVerticalStrut(16));

        infoBody.add(createBoldLabel("Runtime Environment"));
        infoBody.add(Box.createVerticalStrut(4));
        JLabel verLbl = new JLabel("Java JDK 21  •  Swing / AWT / Java 2D  •  Core Java JSON");
        verLbl.setFont(ThemePalette.FONT_SMALL);
        verLbl.setForeground(ThemePalette.textSecondary());
        infoBody.add(verLbl);
        storageCard.add(infoBody, BorderLayout.CENTER);

        JPanel storBtnRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        storBtnRow.setOpaque(false);
        RoundedButton backupBtn = new RoundedButton("Backup Data", ThemePalette.INCOME_GREEN, Color.WHITE);
        backupBtn.addActionListener(e -> backupData());
        RoundedButton restoreBtn = new RoundedButton("Restore Backup", ThemePalette.WARNING_AMBER, Color.WHITE);
        restoreBtn.addActionListener(e -> restoreData());
        RoundedButton openFolderBtn = new RoundedButton("Open Folder", new Color(100, 116, 139), Color.WHITE);
        openFolderBtn.addActionListener(e -> openDataFolder());
        storBtnRow.add(backupBtn);
        storBtnRow.add(restoreBtn);
        storBtnRow.add(openFolderBtn);
        storageCard.add(storBtnRow, BorderLayout.SOUTH);

        gbc.gridx = 0; gbc.weightx = 1.0; gbc.insets = new Insets(0, 0, 0, 0);
        grid.add(prefCard, gbc);

        JPanel topAlign = new JPanel(new BorderLayout());
        topAlign.setOpaque(false);
        topAlign.add(grid, BorderLayout.NORTH);
        add(topAlign, BorderLayout.CENTER);
    }

    private void addField(JPanel form, String label, java.awt.Component comp) {
        JLabel lbl = createBoldLabel(label);
        lbl.setAlignmentX(LEFT_ALIGNMENT);
        form.add(lbl);
        form.add(Box.createVerticalStrut(4));
        form.add(comp);
        form.add(Box.createVerticalStrut(12));
    }

    private JLabel createBoldLabel(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(ThemePalette.FONT_BODY_BOLD);
        lbl.setForeground(ThemePalette.textPrimary());
        return lbl;
    }

    public final void refresh() {
        setBackground(ThemePalette.contentBg());
        userNameField.setText(settingsManager.getSettings().getUserName());
        String code = settingsManager.getSettings().getCurrencyCode();
        for (int i = 0; i < CURRENCIES.length; i++) {
            if (CURRENCIES[i][0].equalsIgnoreCase(code)) {
                currencyCombo.setSelectedIndex(i);
                break;
            }
        }
        themeCombo.setSelectedItem(settingsManager.getSettings().getTheme());
        dateFormatCombo.setSelectedItem(settingsManager.getSettings().getDateFormat());
        dataPathLabel.setText(settingsManager.getDataDirectoryPath().toString());
    }

    private void saveSettings() {
        int idx = Math.max(0, currencyCombo.getSelectedIndex());
        String code = CURRENCIES[idx][0];
        String symbol = CURRENCIES[idx][1];
        String theme = (String) themeCombo.getSelectedItem();
        String dateFmt = (String) dateFormatCombo.getSelectedItem();
        String userName = userNameField.getText().trim();

        ThemePalette.setTheme(theme);
        settingsManager.updateSettings(code, symbol, theme, dateFmt, userName);
        JOptionPane.showMessageDialog(this, "Settings saved successfully!");
    }

    private void backupData() {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setDialogTitle("Select Folder to Save Backup");
        if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            try {
                Path outDir = BackupManager.createBackup(chooser.getSelectedFile().toPath());
                JOptionPane.showMessageDialog(this, "Backup created successfully at:\n" + outDir);
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(this, "Backup failed: " + ex.getMessage(),
                        "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void restoreData() {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setDialogTitle("Select Backup Folder to Restore");
        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            int confirm = JOptionPane.showConfirmDialog(this,
                    "Restore JSON data from the selected backup folder? Current data will be replaced.",
                    "Confirm Restore", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (confirm != JOptionPane.YES_OPTION) return;
            try {
                int count = BackupManager.restoreBackup(chooser.getSelectedFile().toPath());
                onRestoreReload.run();
                JOptionPane.showMessageDialog(this, "Restored " + count + " JSON file(s) successfully!");
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Restore failed: " + ex.getMessage(),
                        "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void openDataFolder() {
        Path path = settingsManager.getDataDirectoryPath();
        try {
            if (Desktop.isDesktopSupported()) {
                Desktop.getDesktop().open(path.toFile());
            } else {
                JOptionPane.showMessageDialog(this, "Data folder: " + path);
            }
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Could not open folder: " + ex.getMessage());
        }
    }
}
