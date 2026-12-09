package com.expensemanager.ui;

import com.expensemanager.manager.SavingsGoalManager;
import com.expensemanager.manager.SettingsManager;
import com.expensemanager.model.SavingsGoal;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * Savings Goals screen for creating goals, adding contributions, editing, and deleting.
 */
public class SavingsGoalPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private final SavingsGoalManager goalManager;
    private final SettingsManager settingsManager;

    private JTextField nameField;
    private JTextField targetField;
    private JTextField initialField;
    private JTextField targetDateField;

    private CardLayout viewLayout;
    private JPanel viewContainer;
    private JPanel goalsGrid;

    public SavingsGoalPanel(SavingsGoalManager goalManager, SettingsManager settingsManager) {
        this.goalManager = goalManager;
        this.settingsManager = settingsManager;

        setLayout(new BorderLayout(16, 16));
        setBorder(BorderFactory.createEmptyBorder(20, 22, 20, 22));
        setBackground(ThemePalette.contentBg());

        buildUI();
        refresh();
    }

    private void buildUI() {
        RoundedPanel formCard = new RoundedPanel(new BorderLayout(10, 10));
        formCard.setBackground(ThemePalette.cardBg());
        formCard.setAccentColor(ThemePalette.BUDGET_PURPLE);
        formCard.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));

        JLabel title = new JLabel("Create New Savings Goal");
        title.setFont(ThemePalette.FONT_SUBTITLE);
        title.setForeground(ThemePalette.textPrimary());
        formCard.add(title, BorderLayout.NORTH);

        JPanel fields = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        fields.setOpaque(false);
        nameField = new JTextField(14);
        targetField = new JTextField(9);
        initialField = new JTextField("0", 8);
        targetDateField = new JTextField(LocalDate.now().plusMonths(6).toString(), 10);

        RoundedButton addBtn = new RoundedButton("+ Create Goal", ThemePalette.PRIMARY, Color.WHITE);
        addBtn.addActionListener(e -> createGoal());

        fields.add(new JLabel("Goal Name:"));
        fields.add(nameField);
        fields.add(new JLabel("Target Amount:"));
        fields.add(targetField);
        fields.add(new JLabel("Saved So Far:"));
        fields.add(initialField);
        fields.add(new JLabel("Target Date (YYYY-MM-DD):"));
        fields.add(targetDateField);
        fields.add(addBtn);

        formCard.add(fields, BorderLayout.CENTER);
        add(formCard, BorderLayout.NORTH);

        viewLayout = new CardLayout();
        viewContainer = new JPanel(viewLayout);
        viewContainer.setOpaque(false);

        RoundedPanel emptyCard = new RoundedPanel(new BorderLayout(), 16);
        emptyCard.setBackground(ThemePalette.cardBg());
        JLabel emptyLbl = new JLabel("No savings goals yet. Create your first savings goal above.", SwingConstants.CENTER);
        emptyLbl.setFont(ThemePalette.FONT_BODY);
        emptyLbl.setForeground(ThemePalette.textSecondary());
        emptyCard.add(emptyLbl, BorderLayout.CENTER);

        goalsGrid = new JPanel(new GridLayout(0, 2, 16, 16));
        goalsGrid.setOpaque(false);
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.add(goalsGrid, BorderLayout.NORTH);

        JScrollPane scroll = new JScrollPane(wrap);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(ThemePalette.contentBg());
        scroll.getVerticalScrollBar().setUnitIncrement(16);

        viewContainer.add(emptyCard, "EMPTY");
        viewContainer.add(scroll, "CARDS");
        add(viewContainer, BorderLayout.CENTER);
    }

    private RoundedPanel createGoalCard(SavingsGoal g) {
        double pct = g.getCompletionPercentage();
        boolean done = pct >= 100.0;
        Color accent = done ? ThemePalette.INCOME_GREEN : ThemePalette.BUDGET_PURPLE;

        RoundedPanel card = new RoundedPanel(new BorderLayout(10, 12), 16);
        card.setBackground(ThemePalette.cardBg());
        card.setAccentColor(accent);
        card.setBorder(BorderFactory.createEmptyBorder(16, 18, 14, 18));

        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        JLabel nameLbl = new JLabel(g.getName());
        nameLbl.setFont(new Font("Segoe UI", Font.BOLD, 16));
        nameLbl.setForeground(ThemePalette.textPrimary());
        String dateInfo = g.getTargetDate() != null ? "Target: " + settingsManager.formatDate(g.getTargetDate()) : "No target date";
        JLabel dateLbl = new JLabel(dateInfo);
        dateLbl.setFont(ThemePalette.FONT_SMALL);
        dateLbl.setForeground(ThemePalette.textSecondary());
        head.add(nameLbl, BorderLayout.WEST);
        head.add(dateLbl, BorderLayout.EAST);
        card.add(head, BorderLayout.NORTH);

        JPanel center = new JPanel();
        center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));
        center.setOpaque(false);

        JLabel pctLbl = new JLabel(String.format("%.1f%% completed", pct));
        pctLbl.setFont(ThemePalette.FONT_BODY_BOLD);
        pctLbl.setForeground(accent);
        center.add(pctLbl);
        center.add(Box.createVerticalStrut(6));

        VisualProgressBar bar = new VisualProgressBar(pct, accent);
        bar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 12));
        center.add(bar);
        center.add(Box.createVerticalStrut(12));

        JPanel metrics = new JPanel(new GridLayout(1, 3, 8, 0));
        metrics.setOpaque(false);
        metrics.add(metric("Target", settingsManager.formatCurrency(g.getTargetAmount()), ThemePalette.textPrimary()));
        metrics.add(metric("Saved", settingsManager.formatCurrency(g.getCurrentAmount()), ThemePalette.INCOME_GREEN));
        metrics.add(metric("Remaining", settingsManager.formatCurrency(g.getRemainingAmount()), ThemePalette.textSecondary()));
        center.add(metrics);
        card.add(center, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        footer.setOpaque(false);
        RoundedButton contribBtn = new RoundedButton("+ Contribute", ThemePalette.INCOME_GREEN, Color.WHITE);
        contribBtn.addActionListener(e -> contribute(g));
        RoundedButton editBtn = new RoundedButton("Edit", ThemePalette.BALANCE_BLUE, Color.WHITE);
        editBtn.addActionListener(e -> editGoal(g));
        RoundedButton delBtn = new RoundedButton("Delete", ThemePalette.EXPENSE_RED, Color.WHITE);
        delBtn.addActionListener(e -> deleteGoal(g));
        footer.add(contribBtn);
        footer.add(editBtn);
        footer.add(delBtn);
        card.add(footer, BorderLayout.SOUTH);

        return card;
    }

    private JPanel metric(String lbl, String val, Color col) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setOpaque(false);
        JLabel l = new JLabel(lbl);
        l.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        l.setForeground(ThemePalette.textSecondary());
        JLabel v = new JLabel(val);
        v.setFont(ThemePalette.FONT_BODY_BOLD);
        v.setForeground(col);
        p.add(l);
        p.add(v);
        return p;
    }

    public final void refresh() {
        setBackground(ThemePalette.contentBg());
        goalsGrid.removeAll();
        List<SavingsGoal> goals = goalManager.getAllGoals();
        if (goals.isEmpty()) {
            viewLayout.show(viewContainer, "EMPTY");
        } else {
            for (SavingsGoal g : goals) {
                goalsGrid.add(createGoalCard(g));
            }
            viewLayout.show(viewContainer, "CARDS");
        }
        goalsGrid.revalidate();
        goalsGrid.repaint();
    }

    private void createGoal() {
        String name = nameField.getText().trim();
        if (name.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Goal name cannot be empty.");
            return;
        }
        double target;
        double initial;
        try {
            target = Double.parseDouble(targetField.getText().trim());
            initial = initialField.getText().trim().isEmpty() ? 0.0 : Double.parseDouble(initialField.getText().trim());
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Please enter valid numeric amounts.");
            return;
        }
        if (target <= 0 || initial < 0) {
            JOptionPane.showMessageDialog(this, "Target must be > 0 and saved amount >= 0.");
            return;
        }
        LocalDate tDate = null;
        if (!targetDateField.getText().trim().isEmpty()) {
            try {
                tDate = LocalDate.parse(targetDateField.getText().trim());
            } catch (DateTimeParseException ex) {
                JOptionPane.showMessageDialog(this, "Invalid date format. Use YYYY-MM-DD.");
                return;
            }
        }
        goalManager.addGoal(new SavingsGoal(name, target, initial, tDate));
        nameField.setText("");
        targetField.setText("");
        initialField.setText("0");
    }

    private void contribute(SavingsGoal g) {
        String raw = JOptionPane.showInputDialog(this, "Enter contribution amount for '" + g.getName() + "':");
        if (raw == null || raw.trim().isEmpty()) {
            return;
        }
        try {
            double amt = Double.parseDouble(raw.trim());
            if (amt <= 0) {
                JOptionPane.showMessageDialog(this, "Contribution must be greater than zero.");
                return;
            }
            goalManager.addContribution(g.getId(), amt);
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Invalid numeric amount.");
        }
    }

    private void editGoal(SavingsGoal g) {
        String newName = JOptionPane.showInputDialog(this, "Goal Name:", g.getName());
        if (newName == null || newName.trim().isEmpty()) return;
        String newTargetRaw = JOptionPane.showInputDialog(this, "Target Amount:", String.valueOf(g.getTargetAmount()));
        if (newTargetRaw == null) return;
        try {
            double newTarget = Double.parseDouble(newTargetRaw.trim());
            if (newTarget <= 0) {
                JOptionPane.showMessageDialog(this, "Target must be greater than zero.");
                return;
            }
            goalManager.updateGoal(g.getId(), newName.trim(), newTarget, g.getCurrentAmount(), g.getTargetDate());
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Invalid target amount.");
        }
    }

    private void deleteGoal(SavingsGoal g) {
        int res = JOptionPane.showConfirmDialog(this, "Delete savings goal '" + g.getName() + "'?",
                "Confirm Delete", JOptionPane.YES_NO_OPTION);
        if (res == JOptionPane.YES_OPTION) {
            goalManager.deleteGoal(g.getId());
        }
    }
}
