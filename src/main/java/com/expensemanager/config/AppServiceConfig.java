package com.expensemanager.config;

import com.expensemanager.manager.BillReminderManager;
import com.expensemanager.manager.BudgetManager;
import com.expensemanager.manager.CategoryManager;
import com.expensemanager.manager.FinancialInsightsEngine;
import com.expensemanager.manager.RecurringTransactionManager;
import com.expensemanager.manager.SavingsGoalManager;
import com.expensemanager.manager.SettingsManager;
import com.expensemanager.manager.TransactionManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Wires existing Core Java manager classes as Spring singletons and enables local CORS for Electron.
 */
@Configuration
public class AppServiceConfig {

    @Bean
    public SettingsManager settingsManager() {
        return new SettingsManager();
    }

    @Bean
    public CategoryManager categoryManager() {
        return new CategoryManager();
    }

    @Bean
    public TransactionManager transactionManager() {
        return new TransactionManager();
    }

    @Bean
    public BudgetManager budgetManager(TransactionManager transactionManager) {
        return new BudgetManager(transactionManager);
    }

    @Bean
    public SavingsGoalManager savingsGoalManager() {
        return new SavingsGoalManager();
    }

    @Bean
    public RecurringTransactionManager recurringTransactionManager(TransactionManager transactionManager) {
        RecurringTransactionManager manager = new RecurringTransactionManager();
        manager.processDueTransactions(transactionManager);
        return manager;
    }

    @Bean
    public BillReminderManager billReminderManager() {
        return new BillReminderManager();
    }

    @Bean
    public FinancialInsightsEngine financialInsightsEngine(TransactionManager transactionManager,
                                                           BudgetManager budgetManager,
                                                           BillReminderManager billReminderManager,
                                                           SettingsManager settingsManager) {
        return new FinancialInsightsEngine(transactionManager, budgetManager, billReminderManager, settingsManager);
    }

    @Bean
    public WebMvcConfigurer corsConfigurer() {
        return new WebMvcConfigurer() {
            @Override
            public void addCorsMappings(CorsRegistry registry) {
                registry.addMapping("/api/**")
                        .allowedOrigins("*")
                        .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS");
            }
        };
    }
}
