package com.expensemanager.ui;

import com.expensemanager.manager.CategoryManager;
import com.expensemanager.manager.RecurringTransactionManager;
import com.expensemanager.manager.SettingsManager;
import com.expensemanager.manager.TransactionManager;
import com.expensemanager.model.RecurringTransaction;
import com.expensemanager.model.RecurringTransaction.Frequency;
import com.expensemanager.model.Transaction.TransactionType;

import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * Recurring Transactions screen for managing Daily, Weekly, and Monthly recurring income/expenses.
 */
public class RecurringTransactionPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private final RecurringTransactionManager recurringManager;
    private final TransactionManager transactionManager;
    private final CategoryManager categoryManager;
    private final SettingsManager settingsManager;

    private JComboBox<TransactionType> typeCombo;
    private JComboBox<String> categoryCombo;
    private JComboBox<Frequency> freqCombo;
    private JTextField amountField;
    private JTextField descField;
    private JTextField startDateField;
    private JTextField endDateField;

    private DefaultTableModel tableModel;
    private JTable table;
    private CardLayout cardLayout;
    private JPanel contentWrap;
    private List<RecurringTransaction> displayed;

    public RecurringTransactionPanel(RecurringTransactionManager recurringManager,
                                     TransactionManager transactionManager,
                                     CategoryManager categoryManager,
                                     SettingsManager settingsManager) {
        this.recurringManager = recurringManager;
        this.transactionManager = transactionManager;
        this.categoryManager = categoryManager;
        this.settingsManager = settingsManager;

        setLayout(new BorderLayout(16, 16));
        setBorder(BorderFactory.createEmptyBorder(20, 22, 20, 22));
        setBackground(ThemePalette.contentBg());

        buildUI();
        refresh();
    }

    private void buildUI() {
        RoundedPanel formCard = new RoundedPanel(new GridLayout(2, 1, 0, 10));
        formCard.setBackground(ThemePalette.cardBg());
        formCard.setAccentColor(ThemePalette.PRIMARY);
        formCard.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));

        JPanel row1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        row1.setOpaque(false);
        typeCombo = new JComboBox<>(TransactionType.values());
        typeCombo.addActionListener(e -> loadCategories());
        categoryCombo = new JComboBox<>();
        freqCombo = new JComboBox<>(Frequency.values());
        amountField = new JTextField(8);
        descField = new JTextField(16);

        row1.add(new JLabel("Type:"));
        row1.add(typeCombo);
        row1.add(new JLabel("Category:"));
        row1.add(categoryCombo);
        row1.add(new JLabel("Frequency:"));
        row1.add(freqCombo);
        row1.add(new JLabel("Amount:"));
        row1.add(amountField);
        row1.add(new JLabel("Description:"));
        row1.add(descField);

        JPanel row2 = new JPanel(new BorderLayout());
        row2.setOpaque(false);
        JPanel dates = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        dates.setOpaque(false);
        startDateField = new JTextField(LocalDate.now().toString(), 10);
        endDateField = new JTextField(10);
        endDateField.setToolTipText("Optional YYYY-MM-DD");
        dates.add(new JLabel("Start Date (YYYY-MM-DD):"));
        dates.add(startDateField);
        dates.add(new JLabel("End Date (Optional):"));
        dates.add(endDateField);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btns.setOpaque(false);
        RoundedButton addBtn = new RoundedButton("+ Add Recurring", ThemePalette.PRIMARY, Color.WHITE);
        addBtn.addActionListener(e -> addRecurring());
        RoundedButton runBtn = new RoundedButton("Process Due Now", ThemePalette.INCOME_GREEN, Color.WHITE);
        runBtn.addActionListener(e -> {
            int count = recurringManager.processDueTransactions(transactionManager);
            JOptionPane.showMessageDialog(this, count + " due recurring transaction(s) generated.");
        });
        btns.add(runBtn);
        btns.add(addBtn);

        row2.add(dates, BorderLayout.WEST);
        row2.add(btns, BorderLayout.EAST);

        formCard.add(row1);
        formCard.add(row2);
        add(formCard, BorderLayout.NORTH);

        RoundedPanel tableCard = new RoundedPanel(new BorderLayout(10, 10));
        tableCard.setBackground(ThemePalette.cardBg());
        tableCard.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

        JPanel bar = new JPanel(new BorderLayout());
        bar.setOpaque(false);
        JLabel tblTitle = new JLabel("Scheduled Recurring Transactions");
        tblTitle.setFont(ThemePalette.FONT_SUBTITLE);
        tblTitle.setForeground(ThemePalette.textPrimary());
        bar.add(tblTitle, BorderLayout.WEST);

        JPanel rowActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rowActions.setOpaque(false);
        RoundedButton toggleBtn = new RoundedButton("Toggle Active", ThemePalette.WARNING_AMBER, Color.WHITE);
        toggleBtn.addActionListener(e -> toggleSelected());
        RoundedButton delBtn = new RoundedButton("Delete", ThemePalette.EXPENSE_RED, Color.WHITE);
        delBtn.addActionListener(e -> deleteSelected());
        rowActions.add(toggleBtn);
        rowActions.add(delBtn);
        bar.add(rowActions, BorderLayout.EAST);
        tableCard.add(bar, BorderLayout.NORTH);

        tableModel = new DefaultTableModel(
                new String[]{"Description", "Type", "Category", "Frequency", "Amount", "Start", "End", "Last Generated", "Status"}, 0) {
            private static final long serialVersionUID = 1L;
            @Override
            public boolean isCellEditable(int r, int c) { return false; }
        };
        table = new JTable(tableModel);
        ThemePalette.styleTable(table, 34);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(ThemePalette.cardBg());

        cardLayout = new CardLayout();
        contentWrap = new JPanel(cardLayout);
        contentWrap.setOpaque(false);
        JLabel empty = new JLabel("No recurring transactions scheduled yet.", JLabel.CENTER);
        empty.setFont(ThemePalette.FONT_BODY);
        empty.setForeground(ThemePalette.textSecondary());

        contentWrap.add(empty, "EMPTY");
        contentWrap.add(scroll, "TABLE");
        tableCard.add(contentWrap, BorderLayout.CENTER);
        add(tableCard, BorderLayout.CENTER);

        loadCategories();
    }

    private void loadCategories() {
        TransactionType type = (TransactionType) typeCombo.getSelectedItem();
        String typeStr = type == null ? "EXPENSE" : type.name();
        categoryCombo.removeAllItems();
        for (String c : categoryManager.getCategoryNamesForType(typeStr)) {
            categoryCombo.addItem(c);
        }
    }

    public final void refresh() {
        setBackground(ThemePalette.contentBg());
        tableModel.setRowCount(0);
        displayed = recurringManager.getAll();
        for (RecurringTransaction r : displayed) {
            tableModel.addRow(new Object[]{
                    r.getDescription(),
                    r.getType().getDisplayName(),
                    r.getCategory(),
                    r.getFrequency().getDisplayName(),
                    settingsManager.formatCurrency(r.getAmount()),
                    settingsManager.formatDate(r.getStartDate()),
                    r.getEndDate() != null ? settingsManager.formatDate(r.getEndDate()) : "-",
                    r.getLastGeneratedDate() != null ? settingsManager.formatDate(r.getLastGeneratedDate()) : "Never",
                    r.isActive() ? "Active" : "Inactive"
            });
        }
        cardLayout.show(contentWrap, displayed.isEmpty() ? "EMPTY" : "TABLE");
    }

    private void addRecurring() {
        String desc = descField.getText().trim();
        if (desc.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Description cannot be empty.");
            return;
        }
        double amt;
        try {
            amt = Double.parseDouble(amountField.getText().trim());
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Invalid numeric amount.");
            return;
        }
        if (amt <= 0) {
            JOptionPane.showMessageDialog(this, "Amount must be greater than zero.");
            return;
        }
        LocalDate start;
        LocalDate end = null;
        try {
            start = LocalDate.parse(startDateField.getText().trim());
            if (!endDateField.getText().trim().isEmpty()) {
                end = LocalDate.parse(endDateField.getText().trim());
            }
        } catch (DateTimeParseException ex) {
            JOptionPane.showMessageDialog(this, "Invalid date format. Use YYYY-MM-DD.");
            return;
        }
        RecurringTransaction rt = new RecurringTransaction(
                (TransactionType) typeCombo.getSelectedItem(),
                (String) categoryCombo.getSelectedItem(),
                "Bank Transfer",
                amt,
                desc,
                (Frequency) freqCombo.getSelectedItem(),
                start,
                end,
                true
        );
        recurringManager.addRecurring(rt);
        recurringManager.processDueTransactions(transactionManager);
        amountField.setText("");
        descField.setText("");
    }

    private void toggleSelected() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= displayed.size()) {
            JOptionPane.showMessageDialog(this, "Please select a recurring schedule.");
            return;
        }
        recurringManager.toggleActive(displayed.get(row).getId());
    }

    private void deleteSelected() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= displayed.size()) {
            JOptionPane.showMessageDialog(this, "Please select a recurring schedule to delete.");
            return;
        }
        int res = JOptionPane.showConfirmDialog(this, "Delete this recurring schedule?",
                "Confirm Delete", JOptionPane.YES_NO_OPTION);
        if (res == JOptionPane.YES_OPTION) {
            recurringManager.deleteRecurring(displayed.get(row).getId());
        }
    }
}
