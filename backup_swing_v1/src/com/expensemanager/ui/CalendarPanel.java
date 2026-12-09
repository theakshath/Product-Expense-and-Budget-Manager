package com.expensemanager.ui;

import com.expensemanager.manager.SettingsManager;
import com.expensemanager.manager.TransactionManager;
import com.expensemanager.model.Transaction;
import com.expensemanager.model.Transaction.TransactionType;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Interactive Financial Calendar screen showing monthly grid, daily income/expense indicators,
 * daily spending totals, month navigation, and day-level transaction inspection.
 */
public class CalendarPanel extends JPanel {
    private static final long serialVersionUID = 1L;
    private final TransactionManager transactionManager;
    private final SettingsManager settingsManager;

    private YearMonth currentMonth = YearMonth.now();
    private LocalDate selectedDate = LocalDate.now();
    private JLabel monthLabel;
    private JPanel gridPanel;
    private JLabel selectedDayTitle;
    private DefaultTableModel dayTableModel;

    public CalendarPanel(TransactionManager transactionManager, SettingsManager settingsManager) {
        this.transactionManager = transactionManager;
        this.settingsManager = settingsManager;

        setLayout(new BorderLayout(16, 16));
        setBorder(BorderFactory.createEmptyBorder(20, 22, 20, 22));
        setBackground(ThemePalette.contentBg());

        buildUI();
        refresh();
    }

    private void buildUI() {
        JPanel split = new JPanel(new GridBagLayout());
        split.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.BOTH;
        gbc.gridy = 0;
        gbc.weighty = 1.0;

        // Left: Calendar Card
        RoundedPanel calCard = new RoundedPanel(new BorderLayout(12, 12));
        calCard.setBackground(ThemePalette.cardBg());
        calCard.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));

        JPanel navBar = new JPanel(new BorderLayout());
        navBar.setOpaque(false);
        RoundedButton prevBtn = new RoundedButton("\u2039 Prev", new Color(100, 116, 139), Color.WHITE);
        prevBtn.addActionListener(e -> {
            currentMonth = currentMonth.minusMonths(1);
            refresh();
        });
        monthLabel = new JLabel("", SwingConstants.CENTER);
        monthLabel.setFont(ThemePalette.FONT_SUBTITLE);
        monthLabel.setForeground(ThemePalette.textPrimary());
        RoundedButton nextBtn = new RoundedButton("Next \u203A", new Color(100, 116, 139), Color.WHITE);
        nextBtn.addActionListener(e -> {
            currentMonth = currentMonth.plusMonths(1);
            refresh();
        });
        navBar.add(prevBtn, BorderLayout.WEST);
        navBar.add(monthLabel, BorderLayout.CENTER);
        navBar.add(nextBtn, BorderLayout.EAST);
        calCard.add(navBar, BorderLayout.NORTH);

        JPanel calBody = new JPanel(new BorderLayout(0, 6));
        calBody.setOpaque(false);
        JPanel dayHeaders = new JPanel(new GridLayout(1, 7, 6, 6));
        dayHeaders.setOpaque(false);
        for (String d : new String[]{"Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"}) {
            JLabel lbl = new JLabel(d, SwingConstants.CENTER);
            lbl.setFont(ThemePalette.FONT_BODY_BOLD);
            lbl.setForeground(ThemePalette.textSecondary());
            dayHeaders.add(lbl);
        }
        calBody.add(dayHeaders, BorderLayout.NORTH);

        gridPanel = new JPanel(new GridLayout(0, 7, 6, 6));
        gridPanel.setOpaque(false);
        calBody.add(gridPanel, BorderLayout.CENTER);
        calCard.add(calBody, BorderLayout.CENTER);

        // Right: Selected Day Transactions
        RoundedPanel detailCard = new RoundedPanel(new BorderLayout(10, 10));
        detailCard.setBackground(ThemePalette.cardBg());
        detailCard.setAccentColor(ThemePalette.PRIMARY);
        detailCard.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));

        selectedDayTitle = new JLabel();
        selectedDayTitle.setFont(ThemePalette.FONT_SUBTITLE);
        selectedDayTitle.setForeground(ThemePalette.textPrimary());
        detailCard.add(selectedDayTitle, BorderLayout.NORTH);

        dayTableModel = new DefaultTableModel(new String[]{"Description", "Category", "Type", "Amount"}, 0) {
            private static final long serialVersionUID = 1L;
            @Override
            public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable dayTable = new JTable(dayTableModel);
        ThemePalette.styleTable(dayTable, 30);
        JScrollPane scroll = new JScrollPane(dayTable);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(ThemePalette.cardBg());
        detailCard.add(scroll, BorderLayout.CENTER);

        gbc.gridx = 0; gbc.weightx = 0.64; gbc.insets = new Insets(0, 0, 0, 12);
        split.add(calCard, gbc);
        gbc.gridx = 1; gbc.weightx = 0.36; gbc.insets = new Insets(0, 12, 0, 0);
        split.add(detailCard, gbc);
        add(split, BorderLayout.CENTER);
    }

    public final void refresh() {
        setBackground(ThemePalette.contentBg());
        monthLabel.setText(currentMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy")));

        Map<LocalDate, List<Transaction>> byDate = new HashMap<>();
        for (Transaction t : transactionManager.getAllTransactions()) {
            if (YearMonth.from(t.getDate()).equals(currentMonth)) {
                byDate.computeIfAbsent(t.getDate(), k -> new ArrayList<>()).add(t);
            }
        }

        gridPanel.removeAll();
        LocalDate first = currentMonth.atDay(1);
        int leadingBlanks = first.getDayOfWeek().getValue() - 1; // Mon=0..Sun=6
        for (int i = 0; i < leadingBlanks; i++) {
            JPanel blank = new JPanel();
            blank.setOpaque(false);
            gridPanel.add(blank);
        }

        int days = currentMonth.lengthOfMonth();
        for (int d = 1; d <= days; d++) {
            LocalDate date = currentMonth.atDay(d);
            List<Transaction> dayTxs = byDate.getOrDefault(date, List.of());
            double inc = dayTxs.stream().filter(t -> t.getType() == TransactionType.INCOME).mapToDouble(Transaction::getAmount).sum();
            double exp = dayTxs.stream().filter(t -> t.getType() == TransactionType.EXPENSE).mapToDouble(Transaction::getAmount).sum();

            boolean isSelected = date.equals(selectedDate);
            RoundedPanel cell = new RoundedPanel(new BorderLayout(2, 2), 10);
            cell.setBackground(isSelected ? ThemePalette.TABLE_SELECTION_BG : ThemePalette.subtleSurfaceBg());
            cell.setDrawShadow(false);
            if (isSelected) {
                cell.setAccentColor(ThemePalette.PRIMARY);
            }
            cell.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
            cell.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            JLabel dayNum = new JLabel(String.valueOf(d));
            dayNum.setFont(ThemePalette.FONT_BODY_BOLD);
            dayNum.setForeground(ThemePalette.textPrimary());
            cell.add(dayNum, BorderLayout.NORTH);

            JPanel indicators = new JPanel();
            indicators.setLayout(new BoxLayout(indicators, BoxLayout.Y_AXIS));
            indicators.setOpaque(false);
            if (inc > 0) {
                JLabel incLbl = new JLabel("+" + compact(inc));
                incLbl.setFont(new Font("Segoe UI", Font.BOLD, 10));
                incLbl.setForeground(ThemePalette.INCOME_GREEN);
                indicators.add(incLbl);
            }
            if (exp > 0) {
                JLabel expLbl = new JLabel("-" + compact(exp));
                expLbl.setFont(new Font("Segoe UI", Font.BOLD, 10));
                expLbl.setForeground(ThemePalette.EXPENSE_RED);
                indicators.add(expLbl);
            }
            cell.add(indicators, BorderLayout.CENTER);

            cell.addMouseListener(new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    selectedDate = date;
                    refresh();
                }
            });
            gridPanel.add(cell);
        }

        gridPanel.revalidate();
        gridPanel.repaint();
        refreshSelectedDayDetails();
    }

    private void refreshSelectedDayDetails() {
        selectedDayTitle.setText("Transactions on " + settingsManager.formatDate(selectedDate));
        dayTableModel.setRowCount(0);
        for (Transaction t : transactionManager.getAllTransactions()) {
            if (t.getDate().equals(selectedDate)) {
                dayTableModel.addRow(new Object[]{
                        t.getDescription(),
                        t.getCategory(),
                        t.getType().getDisplayName(),
                        settingsManager.formatCurrency(t.getAmount())
                });
            }
        }
    }

    private String compact(double val) {
        if (val >= 1000) {
            return String.format("%.1fK", val / 1000);
        }
        return String.format("%.0f", val);
    }
}
