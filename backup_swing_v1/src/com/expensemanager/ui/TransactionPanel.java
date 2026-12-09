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
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * Redesigned Transaction Management screen with live filtered KPI strip,
 * 2-tier filter/action toolbar, SegmentedToggle type filter, and styled ledger table.
 */
public class TransactionPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private final TransactionManager transactionManager;
    private final CategoryManager categoryManager;
    private final SettingsManager settingsManager;
    private final Runnable onNavigateToAdd;

    private JLabel countCardValue;
    private JLabel incomeCardValue;
    private JLabel expenseCardValue;

    private JTextField searchField;
    private SegmentedToggle typeToggle;
    private JComboBox<String> categoryFilterCombo;
    private JTextField fromDateField;
    private JTextField toDateField;
    private JComboBox<String> sortCombo;

    private DefaultTableModel tableModel;
    private JTable table;
    private CardLayout tableCardLayout;
    private JPanel tableContentPanel;
    private JLabel emptyStateLabel;
    private List<Transaction> displayedTransactions;

    public TransactionPanel(TransactionManager transactionManager,
                            CategoryManager categoryManager,
                            SettingsManager settingsManager,
                            Runnable onNavigateToAdd) {
        this.transactionManager = transactionManager;
        this.categoryManager = categoryManager;
        this.settingsManager = settingsManager;
        this.onNavigateToAdd = onNavigateToAdd;

        setLayout(new BorderLayout(14, 14));
        setBorder(BorderFactory.createEmptyBorder(20, 22, 20, 22));
        setBackground(ThemePalette.contentBg());

        buildUI();
        refresh();
    }

    private void buildUI() {
        JPanel topStack = new JPanel();
        topStack.setLayout(new BoxLayout(topStack, BoxLayout.Y_AXIS));
        topStack.setOpaque(false);

        // 1. Live Filtered Summary Strip
        JPanel summaryStrip = new JPanel(new GridLayout(1, 3, 14, 0));
        summaryStrip.setOpaque(false);
        summaryStrip.setMaximumSize(new Dimension(Integer.MAX_VALUE, 74));

        countCardValue = new JLabel("0");
        incomeCardValue = new JLabel();
        expenseCardValue = new JLabel();

        summaryStrip.add(createMiniKpi("Matching Records", countCardValue, ThemePalette.PRIMARY));
        summaryStrip.add(createMiniKpi("Filtered Income", incomeCardValue, ThemePalette.INCOME_GREEN));
        summaryStrip.add(createMiniKpi("Filtered Expenses", expenseCardValue, ThemePalette.EXPENSE_RED));
        topStack.add(summaryStrip);
        topStack.add(Box.createVerticalStrut(12));

        // 2. Reorganized 2-Tier Filter & Action Card
        RoundedPanel filterCard = new RoundedPanel(new GridLayout(2, 1, 0, 10));
        filterCard.setBackground(ThemePalette.cardBg());
        filterCard.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));

        // Row 1: Search + Segmented Type Filter + Add Button
        JPanel row1 = new JPanel(new BorderLayout(12, 0));
        row1.setOpaque(false);

        JPanel searchWrap = new JPanel(new BorderLayout(8, 0));
        searchWrap.setOpaque(false);
        JLabel sLbl = new JLabel("Search:");
        sLbl.setFont(ThemePalette.FONT_BODY_BOLD);
        searchField = new JTextField(18);
        searchField.setPreferredSize(new Dimension(220, 34));
        searchField.setToolTipText("Search description, category, or date");
        searchWrap.add(sLbl, BorderLayout.WEST);
        searchWrap.add(searchField, BorderLayout.CENTER);

        typeToggle = new SegmentedToggle(
                new String[]{"All", "Income", "Expense"},
                new Color[]{ThemePalette.PRIMARY, ThemePalette.INCOME_GREEN, ThemePalette.EXPENSE_RED}
        );
        typeToggle.setOnChange(v -> applyFilters());

        RoundedButton addBtn = new RoundedButton("+ Add Transaction", ThemePalette.PRIMARY, Color.WHITE);
        addBtn.addActionListener(e -> onNavigateToAdd.run());

        row1.add(searchWrap, BorderLayout.WEST);
        row1.add(typeToggle, BorderLayout.CENTER);
        row1.add(addBtn, BorderLayout.EAST);

        // Row 2: Category, Date Range, Sort, Apply/Clear, Edit/Delete
        JPanel row2 = new JPanel(new BorderLayout(10, 0));
        row2.setOpaque(false);

        JPanel filtersLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        filtersLeft.setOpaque(false);
        categoryFilterCombo = new JComboBox<>(new String[]{"All"});
        fromDateField = new JTextField(8);
        fromDateField.setToolTipText("YYYY-MM-DD");
        toDateField = new JTextField(8);
        toDateField.setToolTipText("YYYY-MM-DD");
        sortCombo = new JComboBox<>(new String[]{
                "Date (Newest)", "Date (Oldest)", "Amount (High-Low)", "Amount (Low-High)"
        });
        RoundedButton applyBtn = new RoundedButton("Apply", ThemePalette.PRIMARY, Color.WHITE);
        applyBtn.addActionListener(e -> applyFilters());
        RoundedButton clearBtn = new RoundedButton("Reset", new Color(100, 116, 139), Color.WHITE);
        clearBtn.addActionListener(e -> clearFilters());

        filtersLeft.add(new JLabel("Category:"));
        filtersLeft.add(categoryFilterCombo);
        filtersLeft.add(new JLabel("From:"));
        filtersLeft.add(fromDateField);
        filtersLeft.add(new JLabel("To:"));
        filtersLeft.add(toDateField);
        filtersLeft.add(new JLabel("Sort:"));
        filtersLeft.add(sortCombo);
        filtersLeft.add(applyBtn);
        filtersLeft.add(clearBtn);

        JPanel actionsRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actionsRight.setOpaque(false);
        RoundedButton editBtn = new RoundedButton("Edit", ThemePalette.BALANCE_BLUE, Color.WHITE);
        editBtn.addActionListener(e -> editSelected());
        RoundedButton deleteBtn = new RoundedButton("Delete", ThemePalette.EXPENSE_RED, Color.WHITE);
        deleteBtn.addActionListener(e -> deleteSelected());
        actionsRight.add(editBtn);
        actionsRight.add(deleteBtn);

        row2.add(filtersLeft, BorderLayout.WEST);
        row2.add(actionsRight, BorderLayout.EAST);

        filterCard.add(row1);
        filterCard.add(row2);
        topStack.add(filterCard);
        add(topStack, BorderLayout.NORTH);

        // 3. Modern Ledger Table Card
        RoundedPanel tableCard = new RoundedPanel(new BorderLayout(10, 10));
        tableCard.setBackground(ThemePalette.cardBg());
        tableCard.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

        String[] columns = {"Date", "Description", "Category", "Method", "Type", "Amount"};
        tableModel = new DefaultTableModel(columns, 0) {
            private static final long serialVersionUID = 1L;
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };

        table = new JTable(tableModel);
        ThemePalette.styleTable(table, 36);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        table.getColumnModel().getColumn(4).setCellRenderer(new DefaultTableCellRenderer() {
            private static final long serialVersionUID = 1L;
            @Override
            public Component getTableCellRendererComponent(JTable t, Object val, boolean sel, boolean foc, int r, int c) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(t, val, sel, foc, r, c);
                lbl.setHorizontalAlignment(SwingConstants.CENTER);
                if (!sel) {
                    boolean isInc = "Income".equalsIgnoreCase(String.valueOf(val));
                    lbl.setForeground(isInc ? ThemePalette.INCOME_GREEN : ThemePalette.EXPENSE_RED);
                }
                return lbl;
            }
        });

        DefaultTableCellRenderer rightRenderer = new DefaultTableCellRenderer();
        rightRenderer.setHorizontalAlignment(SwingConstants.RIGHT);
        table.getColumnModel().getColumn(5).setCellRenderer(rightRenderer);

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(ThemePalette.cardBg());

        tableCardLayout = new CardLayout();
        tableContentPanel = new JPanel(tableCardLayout);
        tableContentPanel.setOpaque(false);

        emptyStateLabel = new JLabel("No transactions yet. Start by adding your first income or expense.", SwingConstants.CENTER);
        emptyStateLabel.setFont(ThemePalette.FONT_BODY);
        emptyStateLabel.setForeground(ThemePalette.textSecondary());

        tableContentPanel.add(emptyStateLabel, "EMPTY");
        tableContentPanel.add(scroll, "TABLE");
        tableCard.add(tableContentPanel, BorderLayout.CENTER);

        add(tableCard, BorderLayout.CENTER);
    }

    private RoundedPanel createMiniKpi(String title, JLabel valLbl, Color accent) {
        RoundedPanel card = new RoundedPanel(new BorderLayout(4, 4), 14);
        card.setBackground(ThemePalette.cardBg());
        card.setAccentColor(accent);
        card.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        JLabel tLbl = new JLabel(title);
        tLbl.setFont(ThemePalette.FONT_SMALL);
        tLbl.setForeground(ThemePalette.textSecondary());
        valLbl.setFont(ThemePalette.FONT_SUBTITLE);
        valLbl.setForeground(ThemePalette.textPrimary());
        card.add(tLbl, BorderLayout.NORTH);
        card.add(valLbl, BorderLayout.CENTER);
        return card;
    }

    public final void refresh() {
        setBackground(ThemePalette.contentBg());
        String selectedCat = (String) categoryFilterCombo.getSelectedItem();
        categoryFilterCombo.removeAllItems();
        categoryFilterCombo.addItem("All");
        categoryManager.getAllCategories().forEach(c -> categoryFilterCombo.addItem(c.getName()));
        if (selectedCat != null) {
            categoryFilterCombo.setSelectedItem(selectedCat);
        }
        applyFilters();
    }

    private void clearFilters() {
        searchField.setText("");
        typeToggle.setSelectedOption("All");
        categoryFilterCombo.setSelectedIndex(0);
        fromDateField.setText("");
        toDateField.setText("");
        sortCombo.setSelectedIndex(0);
        applyFilters();
    }

    private void applyFilters() {
        String q = searchField.getText();
        String typeStr = typeToggle.getSelectedOption();
        TransactionType typeFilter = "Income".equalsIgnoreCase(typeStr) ? TransactionType.INCOME
                : ("Expense".equalsIgnoreCase(typeStr) ? TransactionType.EXPENSE : null);
        String categoryFilter = (String) categoryFilterCombo.getSelectedItem();

        LocalDate fromDate = null;
        LocalDate toDate = null;
        try {
            if (!fromDateField.getText().trim().isEmpty()) {
                fromDate = LocalDate.parse(fromDateField.getText().trim());
            }
            if (!toDateField.getText().trim().isEmpty()) {
                toDate = LocalDate.parse(toDateField.getText().trim());
            }
        } catch (DateTimeParseException ex) {
            JOptionPane.showMessageDialog(this, "Invalid date filter. Use YYYY-MM-DD.",
                    "Filter Error", JOptionPane.WARNING_MESSAGE);
            return;
        }

        String sortBy = (String) sortCombo.getSelectedItem();
        displayedTransactions = transactionManager.searchAndFilter(q, typeFilter, categoryFilter, fromDate, toDate, sortBy);

        double filteredInc = 0.0;
        double filteredExp = 0.0;
        tableModel.setRowCount(0);
        for (Transaction t : displayedTransactions) {
            if (t.getType() == TransactionType.INCOME) {
                filteredInc += t.getAmount();
            } else {
                filteredExp += t.getAmount();
            }
            tableModel.addRow(new Object[]{
                    settingsManager.formatDate(t.getDate()),
                    t.getDescription(),
                    t.getCategory(),
                    t.getPaymentMethod(),
                    t.getType().getDisplayName(),
                    settingsManager.formatCurrency(t.getAmount())
            });
        }

        countCardValue.setText(String.valueOf(displayedTransactions.size()));
        incomeCardValue.setText(settingsManager.formatCurrency(filteredInc));
        incomeCardValue.setForeground(ThemePalette.INCOME_GREEN);
        expenseCardValue.setText(settingsManager.formatCurrency(filteredExp));
        expenseCardValue.setForeground(ThemePalette.EXPENSE_RED);

        if (displayedTransactions.isEmpty()) {
            boolean hasAny = !transactionManager.getAllTransactions().isEmpty();
            emptyStateLabel.setText(hasAny
                    ? "No transactions match the current search or filter."
                    : "No transactions yet. Start by adding your first income or expense.");
            tableCardLayout.show(tableContentPanel, "EMPTY");
        } else {
            tableCardLayout.show(tableContentPanel, "TABLE");
        }
    }

    private void editSelected() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= displayedTransactions.size()) {
            JOptionPane.showMessageDialog(this, "Please select a transaction to edit.",
                    "No Selection", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        Transaction tx = displayedTransactions.get(row);
        showEditDialog(tx);
    }

    private void showEditDialog(Transaction tx) {
        JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(this), "Edit Transaction",
                JDialog.ModalityType.APPLICATION_MODAL);
        dialog.setLayout(new BorderLayout(12, 12));
        dialog.setSize(430, 340);
        dialog.setLocationRelativeTo(this);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(16, 16, 8, 16));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JTextField dField = new JTextField(tx.getDate().toString());
        JComboBox<TransactionType> tCombo = new JComboBox<>(TransactionType.values());
        tCombo.setSelectedItem(tx.getType());

        JComboBox<String> cCombo = new JComboBox<>();
        Runnable loadCats = () -> {
            TransactionType sel = (TransactionType) tCombo.getSelectedItem();
            cCombo.removeAllItems();
            for (String n : categoryManager.getCategoryNamesForType(sel.name())) {
                cCombo.addItem(n);
            }
        };
        loadCats.run();
        cCombo.setSelectedItem(tx.getCategory());
        tCombo.addActionListener(e -> loadCats.run());

        JComboBox<String> methodCombo = new JComboBox<>(new String[]{"Cash", "UPI", "Card", "Bank Transfer", "Net Banking"});
        methodCombo.setSelectedItem(tx.getPaymentMethod());
        JTextField aField = new JTextField(String.valueOf(tx.getAmount()));
        JTextField descField = new JTextField(tx.getDescription());

        gbc.gridx = 0; gbc.gridy = 0; form.add(new JLabel("Date (YYYY-MM-DD):"), gbc);
        gbc.gridx = 1; form.add(dField, gbc);
        gbc.gridx = 0; gbc.gridy = 1; form.add(new JLabel("Type:"), gbc);
        gbc.gridx = 1; form.add(tCombo, gbc);
        gbc.gridx = 0; gbc.gridy = 2; form.add(new JLabel("Category:"), gbc);
        gbc.gridx = 1; form.add(cCombo, gbc);
        gbc.gridx = 0; gbc.gridy = 3; form.add(new JLabel("Payment Method:"), gbc);
        gbc.gridx = 1; form.add(methodCombo, gbc);
        gbc.gridx = 0; gbc.gridy = 4; form.add(new JLabel("Amount:"), gbc);
        gbc.gridx = 1; form.add(aField, gbc);
        gbc.gridx = 0; gbc.gridy = 5; form.add(new JLabel("Description:"), gbc);
        gbc.gridx = 1; form.add(descField, gbc);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 10));
        RoundedButton cancelBtn = new RoundedButton("Cancel", new Color(100, 116, 139), Color.WHITE);
        cancelBtn.addActionListener(e -> dialog.dispose());
        RoundedButton saveBtn = new RoundedButton("Save Changes", ThemePalette.PRIMARY, Color.WHITE);
        saveBtn.addActionListener(e -> {
            try {
                LocalDate newDate = LocalDate.parse(dField.getText().trim());
                double newAmt = Double.parseDouble(aField.getText().trim());
                if (newAmt <= 0) {
                    JOptionPane.showMessageDialog(dialog, "Amount must be greater than zero.");
                    return;
                }
                String newDesc = descField.getText().trim();
                if (newDesc.isEmpty()) {
                    JOptionPane.showMessageDialog(dialog, "Description cannot be empty.");
                    return;
                }
                Transaction updated = new Transaction(
                        tx.getId(),
                        newDate,
                        (TransactionType) tCombo.getSelectedItem(),
                        (String) cCombo.getSelectedItem(),
                        (String) methodCombo.getSelectedItem(),
                        newAmt,
                        newDesc,
                        tx.getCreatedAt()
                );
                transactionManager.updateTransaction(updated);
                dialog.dispose();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(dialog, "Please check date (YYYY-MM-DD) and numeric amount.");
            }
        });
        btns.add(cancelBtn);
        btns.add(saveBtn);

        dialog.add(form, BorderLayout.CENTER);
        dialog.add(btns, BorderLayout.SOUTH);
        dialog.setVisible(true);
    }

    private void deleteSelected() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= displayedTransactions.size()) {
            JOptionPane.showMessageDialog(this, "Please select a transaction to delete.",
                    "No Selection", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        Transaction tx = displayedTransactions.get(row);
        int confirm = JOptionPane.showConfirmDialog(this,
                "Delete transaction '" + tx.getDescription() + "' (" + settingsManager.formatCurrency(tx.getAmount()) + ")?",
                "Confirm Delete", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (confirm == JOptionPane.YES_OPTION) {
            transactionManager.deleteTransaction(tx.getId());
        }
    }
}
