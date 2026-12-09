package com.expensemanager.ui;

import com.expensemanager.manager.BillReminderManager;
import com.expensemanager.manager.CategoryManager;
import com.expensemanager.manager.SettingsManager;
import com.expensemanager.model.BillReminder;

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
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * Bill Reminders screen for adding bills, tracking due/reminder dates, and marking bills paid.
 */
public class BillReminderPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private final BillReminderManager billManager;
    private final CategoryManager categoryManager;
    private final SettingsManager settingsManager;

    private JTextField titleField;
    private JComboBox<String> categoryCombo;
    private JTextField amountField;
    private JTextField dueDateField;
    private JTextField reminderDateField;

    private DefaultTableModel tableModel;
    private JTable table;
    private CardLayout cardLayout;
    private JPanel contentWrap;
    private List<BillReminder> displayed;

    public BillReminderPanel(BillReminderManager billManager,
                             CategoryManager categoryManager,
                             SettingsManager settingsManager) {
        this.billManager = billManager;
        this.categoryManager = categoryManager;
        this.settingsManager = settingsManager;

        setLayout(new BorderLayout(16, 16));
        setBorder(BorderFactory.createEmptyBorder(20, 22, 20, 22));
        setBackground(ThemePalette.contentBg());

        buildUI();
        refresh();
    }

    private void buildUI() {
        RoundedPanel formCard = new RoundedPanel(new FlowLayout(FlowLayout.LEFT, 10, 6));
        formCard.setBackground(ThemePalette.cardBg());
        formCard.setAccentColor(ThemePalette.WARNING_AMBER);
        formCard.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

        titleField = new JTextField(12);
        categoryCombo = new JComboBox<>();
        amountField = new JTextField(8);
        dueDateField = new JTextField(LocalDate.now().plusDays(5).toString(), 9);
        reminderDateField = new JTextField(LocalDate.now().plusDays(3).toString(), 9);

        RoundedButton addBtn = new RoundedButton("+ Add Bill", ThemePalette.PRIMARY, Color.WHITE);
        addBtn.addActionListener(e -> addBill());

        formCard.add(new JLabel("Bill Title:"));
        formCard.add(titleField);
        formCard.add(new JLabel("Category:"));
        formCard.add(categoryCombo);
        formCard.add(new JLabel("Amount:"));
        formCard.add(amountField);
        formCard.add(new JLabel("Due (YYYY-MM-DD):"));
        formCard.add(dueDateField);
        formCard.add(new JLabel("Remind:"));
        formCard.add(reminderDateField);
        formCard.add(addBtn);

        add(formCard, BorderLayout.NORTH);

        RoundedPanel tableCard = new RoundedPanel(new BorderLayout(10, 10));
        tableCard.setBackground(ThemePalette.cardBg());
        tableCard.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

        JPanel bar = new JPanel(new BorderLayout());
        bar.setOpaque(false);
        JLabel tblTitle = new JLabel("Pending & Paid Bill Reminders");
        tblTitle.setFont(ThemePalette.FONT_SUBTITLE);
        tblTitle.setForeground(ThemePalette.textPrimary());
        bar.add(tblTitle, BorderLayout.WEST);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btns.setOpaque(false);
        RoundedButton paidBtn = new RoundedButton("Mark as Paid", ThemePalette.INCOME_GREEN, Color.WHITE);
        paidBtn.addActionListener(e -> markPaid());
        RoundedButton delBtn = new RoundedButton("Delete", ThemePalette.EXPENSE_RED, Color.WHITE);
        delBtn.addActionListener(e -> deleteBill());
        btns.add(paidBtn);
        btns.add(delBtn);
        bar.add(btns, BorderLayout.EAST);
        tableCard.add(bar, BorderLayout.NORTH);

        tableModel = new DefaultTableModel(
                new String[]{"Bill Title", "Category", "Amount", "Due Date", "Reminder Date", "Status"}, 0) {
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
        JLabel empty = new JLabel("No bill reminders yet. Add an upcoming bill above.", JLabel.CENTER);
        empty.setFont(ThemePalette.FONT_BODY);
        empty.setForeground(ThemePalette.textSecondary());

        contentWrap.add(empty, "EMPTY");
        contentWrap.add(scroll, "TABLE");
        tableCard.add(contentWrap, BorderLayout.CENTER);
        add(tableCard, BorderLayout.CENTER);
    }

    public final void refresh() {
        setBackground(ThemePalette.contentBg());
        String sel = (String) categoryCombo.getSelectedItem();
        categoryCombo.removeAllItems();
        for (String c : categoryManager.getCategoryNamesForType("EXPENSE")) {
            categoryCombo.addItem(c);
        }
        if (sel != null) categoryCombo.setSelectedItem(sel);

        tableModel.setRowCount(0);
        displayed = billManager.getAllBills();
        for (BillReminder b : displayed) {
            String status = b.isPaid() ? "Paid" : (b.isOverdue() ? "OVERDUE" : "Pending");
            tableModel.addRow(new Object[]{
                    b.getTitle(),
                    b.getCategory(),
                    settingsManager.formatCurrency(b.getAmount()),
                    settingsManager.formatDate(b.getDueDate()),
                    settingsManager.formatDate(b.getReminderDate()),
                    status
            });
        }
        cardLayout.show(contentWrap, displayed.isEmpty() ? "EMPTY" : "TABLE");
    }

    private void addBill() {
        String title = titleField.getText().trim();
        if (title.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Bill title cannot be empty.");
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
        LocalDate due;
        LocalDate rem;
        try {
            due = LocalDate.parse(dueDateField.getText().trim());
            rem = LocalDate.parse(reminderDateField.getText().trim());
        } catch (DateTimeParseException ex) {
            JOptionPane.showMessageDialog(this, "Invalid date format. Use YYYY-MM-DD.");
            return;
        }
        billManager.addBill(new BillReminder(title, (String) categoryCombo.getSelectedItem(), amt, due, rem));
        titleField.setText("");
        amountField.setText("");
    }

    private void markPaid() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= displayed.size()) {
            JOptionPane.showMessageDialog(this, "Please select a bill reminder.");
            return;
        }
        billManager.markAsPaid(displayed.get(row).getId());
    }

    private void deleteBill() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= displayed.size()) {
            JOptionPane.showMessageDialog(this, "Please select a bill reminder to delete.");
            return;
        }
        int res = JOptionPane.showConfirmDialog(this, "Delete selected bill reminder?",
                "Confirm Delete", JOptionPane.YES_NO_OPTION);
        if (res == JOptionPane.YES_OPTION) {
            billManager.deleteBill(displayed.get(row).getId());
        }
    }
}
