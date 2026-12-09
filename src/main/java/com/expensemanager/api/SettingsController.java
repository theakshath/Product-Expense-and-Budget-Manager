package com.expensemanager.api;

import com.expensemanager.manager.BackupManager;
import com.expensemanager.manager.BillReminderManager;
import com.expensemanager.manager.BudgetManager;
import com.expensemanager.manager.CategoryManager;
import com.expensemanager.manager.RecurringTransactionManager;
import com.expensemanager.manager.SavingsGoalManager;
import com.expensemanager.manager.SettingsManager;
import com.expensemanager.manager.TransactionManager;
import com.expensemanager.model.AppSettings;
import org.springframework.web.bind.annotation.*;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/settings")
public class SettingsController {
    private final SettingsManager settingsManager;
    private final CategoryManager categoryManager;
    private final TransactionManager transactionManager;
    private final BudgetManager budgetManager;
    private final SavingsGoalManager savingsGoalManager;
    private final RecurringTransactionManager recurringManager;
    private final BillReminderManager billReminderManager;

    public SettingsController(SettingsManager settingsManager,
                              CategoryManager categoryManager,
                              TransactionManager transactionManager,
                              BudgetManager budgetManager,
                              SavingsGoalManager savingsGoalManager,
                              RecurringTransactionManager recurringManager,
                              BillReminderManager billReminderManager) {
        this.settingsManager = settingsManager;
        this.categoryManager = categoryManager;
        this.transactionManager = transactionManager;
        this.budgetManager = budgetManager;
        this.savingsGoalManager = savingsGoalManager;
        this.recurringManager = recurringManager;
        this.billReminderManager = billReminderManager;
    }

    @GetMapping
    public Map<String, Object> get() {
        AppSettings s = settingsManager.getSettings();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("currencyCode", s.getCurrencyCode());
        m.put("currencySymbol", s.getCurrencySymbol());
        m.put("theme", s.getTheme());
        m.put("dateFormat", s.getDateFormat());
        m.put("userName", s.getUserName());
        m.put("dataDirectory", settingsManager.getDataDirectoryPath().toString());
        return m;
    }

    @PutMapping
    public Map<String, Object> update(@RequestBody Map<String, Object> body) {
        AppSettings current = settingsManager.getSettings();
        String code = String.valueOf(body.getOrDefault("currencyCode", current.getCurrencyCode()));
        String symbol = String.valueOf(body.getOrDefault("currencySymbol", current.getCurrencySymbol()));
        String theme = String.valueOf(body.getOrDefault("theme", current.getTheme()));
        String dateFormat = String.valueOf(body.getOrDefault("dateFormat", current.getDateFormat()));
        String userName = String.valueOf(body.getOrDefault("userName", current.getUserName()));
        settingsManager.updateSettings(code, symbol, theme, dateFormat, userName);
        return get();
    }

    @PostMapping("/backup")
    public Map<String, Object> backup(@RequestBody Map<String, Object> body) throws Exception {
        String dir = String.valueOf(body.getOrDefault("targetDirectory", "backups")).trim();
        Path created = BackupManager.createBackup(Path.of(dir));
        return Map.of("backupPath", created.toAbsolutePath().toString());
    }

    @PostMapping("/restore")
    public Map<String, Object> restore(@RequestBody Map<String, Object> body) throws Exception {
        String dir = String.valueOf(body.getOrDefault("sourceDirectory", "")).trim();
        int count = BackupManager.restoreBackup(Path.of(dir));
        settingsManager.load();
        categoryManager.load();
        transactionManager.load();
        budgetManager.load();
        savingsGoalManager.load();
        recurringManager.load();
        billReminderManager.load();
        return Map.of("restoredFiles", count);
    }
}
