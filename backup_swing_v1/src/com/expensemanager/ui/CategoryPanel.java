package com.expensemanager.ui;

import com.expensemanager.manager.BudgetManager;
import com.expensemanager.manager.CategoryManager;
import com.expensemanager.manager.TransactionManager;
import com.expensemanager.model.Category;

import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.List;

/**
 * Categories management panel allowing viewing, adding, editing, and safe deletion of categories.
 */
public class CategoryPanel extends JPanel {
    private final CategoryManager categoryManager;
    private final TransactionManager transactionManager;
    private final BudgetManager budgetManager;

    private JTextField nameField;
    private JComboBox<String> typeCombo;
    private JComboBox<String> colorCombo;

    private DefaultTableModel tableModel;
    private JTable table;
    private List<Category> displayedCategories;

    private static final String[][] COLOR_PRESETS = {
            {"Blue", "#3B82F6"},
            {"Orange", "#F97316"},
            {"Green", "#10B981"},
            {"Pink", "#EC4899"},
            {"Purple", "#8B5CF6"},
            {"Red", "#EF4444"},
            {"Amber", "#EAB308"},
            {"Teal", "#14B8A6"},
            {"Slate", "#64748B"}
    };

    public CategoryPanel(CategoryManager categoryManager,
                         TransactionManager transactionManager,
                         BudgetManager budgetManager) {
        this.categoryManager = categoryManager;
        this.transactionManager = transactionManager;
        this.budgetManager = budgetManager;

        setLayout(new BorderLayout(14, 14));
        setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        setBackground(ThemePalette.contentBg());

        buildUI();
        refresh();
    }

    private void buildUI() {
        RoundedPanel addCard = new RoundedPanel(new FlowLayout(FlowLayout.LEFT, 10, 6));
        addCard.setBackground(ThemePalette.cardBg());
        addCard.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));

        nameField = new JTextField(15);
        nameField.setPreferredSize(new Dimension(180, 32));
        typeCombo = new JComboBox<>(new String[]{"EXPENSE", "INCOME", "BOTH"});
        colorCombo = new JComboBox<>();
        for (String[] preset : COLOR_PRESETS) {
            colorCombo.addItem(preset[0] + " (" + preset[1] + ")");
        }

        RoundedButton addBtn = new RoundedButton("+ Add Category", ThemePalette.PRIMARY, Color.WHITE);
        addBtn.addActionListener(e -> addCategory());

        addCard.add(new JLabel("Name:"));
        addCard.add(nameField);
        addCard.add(new JLabel("Type:"));
        addCard.add(typeCombo);
        addCard.add(new JLabel("Color:"));
        addCard.add(colorCombo);
        addCard.add(addBtn);

        add(addCard, BorderLayout.NORTH);

        RoundedPanel tableCard = new RoundedPanel(new BorderLayout(10, 10));
        tableCard.setBackground(ThemePalette.cardBg());
        tableCard.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

        JPanel bar = new JPanel(new BorderLayout());
        bar.setOpaque(false);
        JLabel title = new JLabel("Available Categories");
        title.setFont(ThemePalette.FONT_SUBTITLE);
        title.setForeground(ThemePalette.textPrimary());
        bar.add(title, BorderLayout.WEST);

        JPanel btns = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btns.setOpaque(false);
        RoundedButton editBtn = new RoundedButton("Edit Selected", ThemePalette.BALANCE_BLUE, Color.WHITE);
        editBtn.addActionListener(e -> editSelected());
        RoundedButton delBtn = new RoundedButton("Delete Selected", ThemePalette.EXPENSE_RED, Color.WHITE);
        delBtn.addActionListener(e -> deleteSelected());
        btns.add(editBtn);
        btns.add(delBtn);
        bar.add(btns, BorderLayout.EAST);
        tableCard.add(bar, BorderLayout.NORTH);

        tableModel = new DefaultTableModel(new String[]{"Name", "Type", "Color", "Transactions", "Budgets"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        table = new JTable(tableModel);
        ThemePalette.styleTable(table, 32);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        table.getColumnModel().getColumn(2).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object val, boolean sel, boolean foc, int r, int c) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(t, val, sel, foc, r, c);
                String hex = String.valueOf(val);
                if (!sel) {
                    lbl.setForeground(ThemePalette.parseHex(hex, ThemePalette.textPrimary()));
                }
                return lbl;
            }
        });

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(ThemePalette.cardBg());
        tableCard.add(scroll, BorderLayout.CENTER);
        add(tableCard, BorderLayout.CENTER);
    }

    public final void refresh() {
        setBackground(ThemePalette.contentBg());
        tableModel.setRowCount(0);
        displayedCategories = categoryManager.getAllCategories();
        for (Category c : displayedCategories) {
            int txCount = transactionManager.countByCategory(c.getName());
            int bCount = budgetManager.countByCategory(c.getName());
            tableModel.addRow(new Object[]{
                    c.getName(),
                    c.getType(),
                    c.getColorHex(),
                    txCount,
                    bCount
            });
        }
    }

    private String selectedHex() {
        int idx = Math.max(0, colorCombo.getSelectedIndex());
        return COLOR_PRESETS[idx][1];
    }

    private void addCategory() {
        String name = nameField.getText().trim();
        if (name.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Category name cannot be empty.");
            return;
        }
        String type = (String) typeCombo.getSelectedItem();
        boolean added = categoryManager.addCategory(name, type, selectedHex());
        if (!added) {
            JOptionPane.showMessageDialog(this, "Category '" + name + "' already exists.");
            return;
        }
        nameField.setText("");
    }

    private void editSelected() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= displayedCategories.size()) {
            JOptionPane.showMessageDialog(this, "Please select a category to edit.");
            return;
        }
        Category cat = displayedCategories.get(row);
        String oldName = cat.getName();
        String newName = JOptionPane.showInputDialog(this, "Rename category:", oldName);
        if (newName == null || newName.trim().isEmpty()) {
            return;
        }
        boolean ok = categoryManager.updateCategory(cat.getId(), newName.trim(), cat.getType(), cat.getColorHex());
        if (!ok) {
            JOptionPane.showMessageDialog(this, "Another category with that name already exists.");
            return;
        }
        if (!oldName.equalsIgnoreCase(newName.trim())) {
            transactionManager.renameCategoryInTransactions(oldName, newName.trim());
            budgetManager.renameCategoryInBudgets(oldName, newName.trim());
        }
    }

    private void deleteSelected() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= displayedCategories.size()) {
            JOptionPane.showMessageDialog(this, "Please select a category to delete.");
            return;
        }
        Category cat = displayedCategories.get(row);
        int txCount = transactionManager.countByCategory(cat.getName());
        int bCount = budgetManager.countByCategory(cat.getName());
        if (txCount > 0 || bCount > 0) {
            JOptionPane.showMessageDialog(this,
                    "Cannot delete '" + cat.getName() + "' because it is used by "
                            + txCount + " transaction(s) and " + bCount + " budget(s).",
                    "Safe Delete Protection", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(this,
                "Delete category '" + cat.getName() + "'?",
                "Confirm Delete", JOptionPane.YES_NO_OPTION);
        if (confirm == JOptionPane.YES_OPTION) {
            categoryManager.deleteCategory(cat.getId());
        }
    }
}
