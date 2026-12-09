package com.expensemanager.ui;

import com.expensemanager.manager.CategoryManager;
import com.expensemanager.manager.SettingsManager;
import com.expensemanager.manager.TransactionManager;
import com.expensemanager.model.Transaction;
import com.expensemanager.model.Transaction.TransactionType;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * Redesigned Add Transaction screen with SegmentedToggle (Expense/Income),
 * prominent hero amount input, 2-column layout, and live transaction preview card.
 */
public class AddTransactionPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private final TransactionManager transactionManager;
    private final CategoryManager categoryManager;
    private final SettingsManager settingsManager;

    private SegmentedToggle typeToggle;
    private JLabel currPrefix;
    private JTextField dateField;
    private JComboBox<String> categoryCombo;
    private JComboBox<String> paymentMethodCombo;
    private JTextField amountField;
    private JTextArea descriptionArea;

    // Live Preview Labels
    private JLabel previewTypeBadge;
    private JLabel previewAmountLabel;
    private JLabel previewCategoryLabel;
    private JLabel previewDateLabel;
    private JLabel previewDescLabel;

    public AddTransactionPanel(TransactionManager transactionManager,
                               CategoryManager categoryManager,
                               SettingsManager settingsManager) {
        this.transactionManager = transactionManager;
        this.categoryManager = categoryManager;
        this.settingsManager = settingsManager;

        setLayout(new BorderLayout());
        setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));
        setBackground(ThemePalette.contentBg());

        buildUI();
        refreshCategories();
        updatePreview();
    }

    private void buildUI() {
        JPanel split = new JPanel(new GridBagLayout());
        split.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.BOTH;
        gbc.gridy = 0;
        gbc.weighty = 1.0;

        // Left: Main Form Card
        RoundedPanel formCard = new RoundedPanel(new BorderLayout(16, 16));
        formCard.setBackground(ThemePalette.cardBg());
        formCard.setAccentColor(ThemePalette.PRIMARY);
        formCard.setBorder(BorderFactory.createEmptyBorder(24, 28, 24, 28));

        JPanel head = new JPanel();
        head.setLayout(new BoxLayout(head, BoxLayout.Y_AXIS));
        head.setOpaque(false);
        JLabel heading = new JLabel("Record Transaction");
        heading.setFont(new Font("Segoe UI", Font.BOLD, 22));
        heading.setForeground(ThemePalette.textPrimary());
        JLabel sub = new JLabel("Enter income or expense details below. Saved immediately to JSON.");
        sub.setFont(ThemePalette.FONT_SMALL);
        sub.setForeground(ThemePalette.textSecondary());
        head.add(heading);
        head.add(Box.createVerticalStrut(4));
        head.add(sub);
        formCard.add(head, BorderLayout.NORTH);

        JPanel body = new JPanel();
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setOpaque(false);

        // 1. Segmented Toggle
        typeToggle = new SegmentedToggle(
                new String[]{"Expense", "Income"},
                new Color[]{ThemePalette.EXPENSE_RED, ThemePalette.INCOME_GREEN}
        );
        typeToggle.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        typeToggle.setAlignmentX(LEFT_ALIGNMENT);
        typeToggle.setOnChange(selected -> {
            refreshCategories();
            updatePreview();
        });
        body.add(typeToggle);
        body.add(Box.createVerticalStrut(18));

        // 2. Hero Amount Input
        JLabel amtTitle = createFieldLabel("Amount");
        amtTitle.setAlignmentX(LEFT_ALIGNMENT);
        body.add(amtTitle);
        body.add(Box.createVerticalStrut(6));

        RoundedPanel amountBox = new RoundedPanel(new BorderLayout(10, 0), 12);
        amountBox.setBackground(ThemePalette.TABLE_HEADER_BG);
        amountBox.setDrawShadow(false);
        amountBox.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
        amountBox.setMaximumSize(new Dimension(Integer.MAX_VALUE, 58));
        amountBox.setAlignmentX(LEFT_ALIGNMENT);

        currPrefix = new JLabel(settingsManager.getSettings().getCurrencySymbol());
        currPrefix.setFont(new Font("Segoe UI", Font.BOLD, 24));
        currPrefix.setForeground(ThemePalette.textSecondary());

        amountField = new JTextField();
        amountField.setFont(new Font("Segoe UI", Font.BOLD, 24));
        amountField.setForeground(ThemePalette.textPrimary());
        amountField.setOpaque(false);
        amountField.setBorder(BorderFactory.createEmptyBorder());
        amountBox.add(currPrefix, BorderLayout.WEST);
        amountBox.add(amountField, BorderLayout.CENTER);
        body.add(amountBox);
        body.add(Box.createVerticalStrut(16));

        // 3. Date, Category & Payment Method 3-Column Grid
        JPanel threeCol = new JPanel(new GridLayout(1, 3, 12, 0));
        threeCol.setOpaque(false);
        threeCol.setMaximumSize(new Dimension(Integer.MAX_VALUE, 68));
        threeCol.setAlignmentX(LEFT_ALIGNMENT);

        JPanel dateCol = new JPanel(new BorderLayout(6, 6));
        dateCol.setOpaque(false);
        dateCol.add(createFieldLabel("Date (YYYY-MM-DD)"), BorderLayout.NORTH);
        JPanel dateRow = new JPanel(new BorderLayout(6, 0));
        dateRow.setOpaque(false);
        dateField = new JTextField(LocalDate.now().toString());
        dateField.setFont(ThemePalette.FONT_BODY);
        dateField.setPreferredSize(new Dimension(110, 36));
        RoundedButton todayBtn = new RoundedButton("Today", ThemePalette.PRIMARY, Color.WHITE);
        todayBtn.addActionListener(e -> dateField.setText(LocalDate.now().toString()));
        dateRow.add(dateField, BorderLayout.CENTER);
        dateRow.add(todayBtn, BorderLayout.EAST);
        dateCol.add(dateRow, BorderLayout.CENTER);

        JPanel catCol = new JPanel(new BorderLayout(6, 6));
        catCol.setOpaque(false);
        catCol.add(createFieldLabel("Category"), BorderLayout.NORTH);
        categoryCombo = new JComboBox<>();
        categoryCombo.setFont(ThemePalette.FONT_BODY);
        categoryCombo.setPreferredSize(new Dimension(140, 36));
        categoryCombo.addActionListener(e -> updatePreview());
        catCol.add(categoryCombo, BorderLayout.CENTER);

        JPanel payCol = new JPanel(new BorderLayout(6, 6));
        payCol.setOpaque(false);
        payCol.add(createFieldLabel("Payment Method"), BorderLayout.NORTH);
        paymentMethodCombo = new JComboBox<>(new String[]{"Cash", "UPI", "Card", "Bank Transfer", "Net Banking"});
        paymentMethodCombo.setFont(ThemePalette.FONT_BODY);
        paymentMethodCombo.setPreferredSize(new Dimension(140, 36));
        payCol.add(paymentMethodCombo, BorderLayout.CENTER);

        threeCol.add(dateCol);
        threeCol.add(catCol);
        threeCol.add(payCol);
        body.add(threeCol);
        body.add(Box.createVerticalStrut(16));

        // 4. Description
        JLabel descLbl = createFieldLabel("Description / Notes");
        descLbl.setAlignmentX(LEFT_ALIGNMENT);
        body.add(descLbl);
        body.add(Box.createVerticalStrut(6));

        descriptionArea = new JTextArea(3, 24);
        descriptionArea.setFont(ThemePalette.FONT_BODY);
        descriptionArea.setLineWrap(true);
        descriptionArea.setWrapStyleWord(true);
        descriptionArea.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        JScrollPane descScroll = new JScrollPane(descriptionArea);
        descScroll.setAlignmentX(LEFT_ALIGNMENT);
        descScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 90));
        body.add(descScroll);

        formCard.add(body, BorderLayout.CENTER);

        // Action Buttons
        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        btnPanel.setOpaque(false);
        RoundedButton resetBtn = new RoundedButton("Reset Form", new Color(100, 116, 139), Color.WHITE);
        resetBtn.addActionListener(e -> resetForm());
        RoundedButton saveBtn = new RoundedButton("Save Transaction", ThemePalette.PRIMARY, Color.WHITE);
        saveBtn.addActionListener(e -> saveTransaction());
        btnPanel.add(resetBtn);
        btnPanel.add(saveBtn);
        formCard.add(btnPanel, BorderLayout.SOUTH);

        // Right: Live Preview Card
        RoundedPanel previewCard = new RoundedPanel(new BorderLayout(12, 16));
        previewCard.setBackground(ThemePalette.cardBg());
        previewCard.setBorder(BorderFactory.createEmptyBorder(24, 24, 24, 24));

        JLabel prevTitle = new JLabel("Live Receipt Preview");
        prevTitle.setFont(ThemePalette.FONT_SUBTITLE);
        prevTitle.setForeground(ThemePalette.textPrimary());
        previewCard.add(prevTitle, BorderLayout.NORTH);

        RoundedPanel receipt = new RoundedPanel(new BorderLayout(10, 14), 14);
        receipt.setBackground(ThemePalette.TABLE_HEADER_BG);
        receipt.setDrawShadow(false);
        receipt.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        previewTypeBadge = new JLabel("EXPENSE", SwingConstants.CENTER);
        previewTypeBadge.setFont(new Font("Segoe UI", Font.BOLD, 11));
        previewTypeBadge.setOpaque(true);
        previewTypeBadge.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));

        previewAmountLabel = new JLabel("0.00");
        previewAmountLabel.setFont(new Font("Segoe UI", Font.BOLD, 28));
        previewAmountLabel.setForeground(ThemePalette.textPrimary());

        JPanel receiptTop = new JPanel(new BorderLayout(8, 10));
        receiptTop.setOpaque(false);
        JPanel badgeWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        badgeWrap.setOpaque(false);
        badgeWrap.add(previewTypeBadge);
        receiptTop.add(badgeWrap, BorderLayout.NORTH);
        receiptTop.add(previewAmountLabel, BorderLayout.CENTER);
        receipt.add(receiptTop, BorderLayout.NORTH);

        JPanel meta = new JPanel(new GridLayout(3, 2, 8, 10));
        meta.setOpaque(false);
        previewCategoryLabel = new JLabel("-");
        previewCategoryLabel.setFont(ThemePalette.FONT_BODY_BOLD);
        previewDateLabel = new JLabel(LocalDate.now().toString());
        previewDateLabel.setFont(ThemePalette.FONT_BODY_BOLD);
        previewDescLabel = new JLabel("-");
        previewDescLabel.setFont(ThemePalette.FONT_BODY);

        meta.add(createMutedLabel("Category"));
        meta.add(previewCategoryLabel);
        meta.add(createMutedLabel("Date"));
        meta.add(previewDateLabel);
        meta.add(createMutedLabel("Description"));
        meta.add(previewDescLabel);
        receipt.add(meta, BorderLayout.CENTER);

        previewCard.add(receipt, BorderLayout.CENTER);

        JLabel tipLbl = new JLabel("Validation: Amount > 0, valid YYYY-MM-DD date, and description required.");
        tipLbl.setFont(ThemePalette.FONT_SMALL);
        tipLbl.setForeground(ThemePalette.textSecondary());
        previewCard.add(tipLbl, BorderLayout.SOUTH);

        gbc.gridx = 0; gbc.weightx = 0.62; gbc.insets = new Insets(0, 0, 0, 12);
        split.add(formCard, gbc);
        gbc.gridx = 1; gbc.weightx = 0.38; gbc.insets = new Insets(0, 12, 0, 0);
        split.add(previewCard, gbc);

        JPanel topAlign = new JPanel(new BorderLayout());
        topAlign.setOpaque(false);
        topAlign.add(split, BorderLayout.NORTH);
        add(topAlign, BorderLayout.CENTER);

        attachPreviewListeners();
    }

    private void attachPreviewListeners() {
        DocumentListener dl = new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { updatePreview(); }
            @Override public void removeUpdate(DocumentEvent e) { updatePreview(); }
            @Override public void changedUpdate(DocumentEvent e) { updatePreview(); }
        };
        amountField.getDocument().addDocumentListener(dl);
        dateField.getDocument().addDocumentListener(dl);
        descriptionArea.getDocument().addDocumentListener(dl);
    }

    private void updatePreview() {
        TransactionType type = getSelectedType();
        if (type == TransactionType.INCOME) {
            previewTypeBadge.setText("INCOME");
            previewTypeBadge.setBackground(ThemePalette.INCOME_BG);
            previewTypeBadge.setForeground(ThemePalette.INCOME_GREEN);
        } else {
            previewTypeBadge.setText("EXPENSE");
            previewTypeBadge.setBackground(ThemePalette.EXPENSE_BG);
            previewTypeBadge.setForeground(ThemePalette.EXPENSE_RED);
        }
        String amt = amountField.getText().trim();
        previewAmountLabel.setText(amt.isEmpty() ? "0.00" : amt);
        Object cat = categoryCombo.getSelectedItem();
        previewCategoryLabel.setText(cat == null ? "-" : cat.toString());
        String d = dateField.getText().trim();
        previewDateLabel.setText(d.isEmpty() ? "-" : d);
        String desc = descriptionArea.getText().trim();
        previewDescLabel.setText(desc.isEmpty() ? "-" : (desc.length() > 24 ? desc.substring(0, 24) + "..." : desc));
    }

    private JLabel createFieldLabel(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(ThemePalette.FONT_BODY_BOLD);
        lbl.setForeground(ThemePalette.textPrimary());
        return lbl;
    }

    private JLabel createMutedLabel(String text) {
        JLabel lbl = new JLabel(text);
        lbl.setFont(ThemePalette.FONT_SMALL);
        lbl.setForeground(ThemePalette.textSecondary());
        return lbl;
    }

    private TransactionType getSelectedType() {
        return "Income".equalsIgnoreCase(typeToggle.getSelectedOption())
                ? TransactionType.INCOME : TransactionType.EXPENSE;
    }

    public void presetType(TransactionType type) {
        if (type != null) {
            typeToggle.setSelectedOption(type == TransactionType.INCOME ? "Income" : "Expense");
            refreshCategories();
            updatePreview();
        }
    }

    public final void refreshCategories() {
        setBackground(ThemePalette.contentBg());
        if (currPrefix != null) {
            currPrefix.setText(settingsManager.getSettings().getCurrencySymbol());
        }
        TransactionType selectedType = getSelectedType();
        List<String> names = categoryManager.getCategoryNamesForType(selectedType.name());
        String current = (String) categoryCombo.getSelectedItem();
        categoryCombo.removeAllItems();
        for (String name : names) {
            categoryCombo.addItem(name);
        }
        if (current != null && names.contains(current)) {
            categoryCombo.setSelectedItem(current);
        }
    }

    private void resetForm() {
        dateField.setText(LocalDate.now().toString());
        typeToggle.setSelectedOption("Expense");
        refreshCategories();
        amountField.setText("");
        descriptionArea.setText("");
        updatePreview();
    }

    private void saveTransaction() {
        String dateRaw = dateField.getText().trim();
        if (dateRaw.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please enter a transaction date (YYYY-MM-DD).",
                    "Validation Error", JOptionPane.WARNING_MESSAGE);
            return;
        }
        LocalDate date;
        try {
            date = LocalDate.parse(dateRaw);
        } catch (DateTimeParseException ex) {
            JOptionPane.showMessageDialog(this, "Invalid date format. Use YYYY-MM-DD (e.g., 2026-12-01).",
                    "Validation Error", JOptionPane.WARNING_MESSAGE);
            return;
        }

        TransactionType type = getSelectedType();
        String category = (String) categoryCombo.getSelectedItem();
        if (category == null || category.isBlank()) {
            JOptionPane.showMessageDialog(this, "Please select a category.",
                    "Validation Error", JOptionPane.WARNING_MESSAGE);
            return;
        }

        String amountRaw = amountField.getText().trim();
        double amount;
        try {
            amount = Double.parseDouble(amountRaw);
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Please enter a valid numeric amount.",
                    "Validation Error", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (amount <= 0) {
            JOptionPane.showMessageDialog(this, "Amount must be greater than zero.",
                    "Validation Error", JOptionPane.WARNING_MESSAGE);
            return;
        }

        String desc = descriptionArea.getText().trim();
        if (desc.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please enter a short description for this transaction.",
                    "Validation Error", JOptionPane.WARNING_MESSAGE);
            return;
        }

        String paymentMethod = (String) paymentMethodCombo.getSelectedItem();
        Transaction tx = new Transaction(date, type, category, paymentMethod, amount, desc);
        transactionManager.addTransaction(tx);
        JOptionPane.showMessageDialog(this, "Transaction saved successfully!",
                "Success", JOptionPane.INFORMATION_MESSAGE);
        resetForm();
    }
}
