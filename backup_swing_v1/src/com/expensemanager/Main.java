package com.expensemanager;

import com.expensemanager.manager.BillReminderManager;
import com.expensemanager.manager.BudgetManager;
import com.expensemanager.manager.CategoryManager;
import com.expensemanager.manager.FinancialInsightsEngine;
import com.expensemanager.manager.RecurringTransactionManager;
import com.expensemanager.manager.SavingsGoalManager;
import com.expensemanager.manager.SettingsManager;
import com.expensemanager.manager.TransactionManager;
import com.expensemanager.ui.DashboardFrame;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Application entry point for Personal Expense and Budget Manager.
 */
public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
            }

            SettingsManager settingsManager = new SettingsManager();
            CategoryManager categoryManager = new CategoryManager();
            TransactionManager transactionManager = new TransactionManager();
            BudgetManager budgetManager = new BudgetManager(transactionManager);
            SavingsGoalManager savingsGoalManager = new SavingsGoalManager();
            RecurringTransactionManager recurringManager = new RecurringTransactionManager();
            BillReminderManager billReminderManager = new BillReminderManager();

            // Process any due recurring transactions safely without duplicates
            recurringManager.processDueTransactions(transactionManager);

            FinancialInsightsEngine insightsEngine = new FinancialInsightsEngine(
                    transactionManager, budgetManager, billReminderManager, settingsManager
            );

            DashboardFrame frame = new DashboardFrame(
                    transactionManager,
                    budgetManager,
                    categoryManager,
                    settingsManager,
                    savingsGoalManager,
                    recurringManager,
                    billReminderManager,
                    insightsEngine
            );
            frame.setVisible(true);
        });
    }
}
