package com.expensemanager.api;

import com.expensemanager.manager.BudgetManager;
import com.expensemanager.manager.CategoryManager;
import com.expensemanager.manager.FinancialInsightsEngine;
import com.expensemanager.manager.FinancialInsightsEngine.HealthScoreResult;
import com.expensemanager.manager.ReportExporter;
import com.expensemanager.manager.SettingsManager;
import com.expensemanager.manager.TransactionManager;
import com.expensemanager.model.Budget;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

@RestController
@RequestMapping("/api/reports")
public class ReportController {
    private final TransactionManager transactionManager;
    private final BudgetManager budgetManager;
    private final CategoryManager categoryManager;
    private final SettingsManager settingsManager;
    private final FinancialInsightsEngine insightsEngine;

    public ReportController(TransactionManager transactionManager,
                            BudgetManager budgetManager,
                            CategoryManager categoryManager,
                            SettingsManager settingsManager,
                            FinancialInsightsEngine insightsEngine) {
        this.transactionManager = transactionManager;
        this.budgetManager = budgetManager;
        this.categoryManager = categoryManager;
        this.settingsManager = settingsManager;
        this.insightsEngine = insightsEngine;
    }

    @GetMapping("/summary")
    public Map<String, Object> summary() {
        List<Map<String, Object>> daily = new ArrayList<>();
        for (Map.Entry<LocalDate, Double> e : transactionManager.getDailyExpenseSummary().entrySet()) {
            daily.add(Map.of("date", e.getKey().toString(), "amount", MoneyUtil.of(e.getValue())));
        }

        List<Map<String, Object>> weekly = new ArrayList<>();
        for (Map.Entry<String, Double> e : transactionManager.getWeeklyExpenseSummary().entrySet()) {
            weekly.add(Map.of("week", e.getKey(), "amount", MoneyUtil.of(e.getValue())));
        }

        List<Map<String, Object>> monthly = new ArrayList<>();
        for (Map.Entry<YearMonth, Double> e : transactionManager.getMonthlyExpenseSummary().entrySet()) {
            monthly.add(Map.of("month", e.getKey().toString(), "amount", MoneyUtil.of(e.getValue())));
        }

        Map<String, Double> byCat = transactionManager.getExpenseByCategory();
        BigDecimal totalCat = BigDecimal.ZERO;
        for (Double v : byCat.values()) totalCat = totalCat.add(MoneyUtil.of(v));

        List<Map<String, Object>> categoryReport = new ArrayList<>();
        for (Map.Entry<String, Double> e : byCat.entrySet()) {
            BigDecimal amt = MoneyUtil.of(e.getValue());
            categoryReport.add(Map.of(
                    "category", e.getKey(),
                    "amount", amt,
                    "percentage", MoneyUtil.pct(amt, totalCat),
                    "colorHex", categoryManager.getColorHex(e.getKey())
            ));
        }

        List<Map<String, Object>> budgetUtil = new ArrayList<>();
        for (Budget b : budgetManager.getAllBudgets()) {
            BigDecimal limit = MoneyUtil.of(b.getLimitAmount());
            BigDecimal spent = MoneyUtil.of(budgetManager.getSpentAmount(b.getCategory(), b.getMonth()));
            budgetUtil.add(Map.of(
                    "month", b.getMonth().toString(),
                    "category", b.getCategory(),
                    "limitAmount", limit,
                    "spent", spent,
                    "remaining", limit.subtract(spent),
                    "percentage", MoneyUtil.pct(spent, limit),
                    "status", budgetManager.getBudgetStatus(b).getLabel()
            ));
        }

        List<Map<String, Object>> incomeVsExpense = new ArrayList<>();
        for (Map.Entry<YearMonth, double[]> e : transactionManager.getMonthlyIncomeAndExpenses(12).entrySet()) {
            incomeVsExpense.add(Map.of(
                    "month", e.getKey().toString(),
                    "income", MoneyUtil.of(e.getValue()[0]),
                    "expense", MoneyUtil.of(e.getValue()[1])
            ));
        }

        HealthScoreResult hs = insightsEngine.calculateHealthScore();
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("daily", daily);
        res.put("weekly", weekly);
        res.put("monthly", monthly);
        res.put("categoryReport", categoryReport);
        res.put("budgetUtilization", budgetUtil);
        res.put("incomeVsExpense", incomeVsExpense);
        res.put("insights", insightsEngine.generateInsights());
        res.put("healthScore", Map.of("score", hs.score(), "rating", hs.rating(), "factors", hs.factors()));
        return res;
    }

    @GetMapping("/export/csv")
    public ResponseEntity<byte[]> exportCsv() throws Exception {
        Path tmp = Files.createTempFile("transactions_", ".csv");
        try {
            ReportExporter.exportTransactionsCsv(tmp, transactionManager, settingsManager);
            byte[] bytes = Files.readAllBytes(tmp);
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=transactions_export.csv")
                    .contentType(MediaType.parseMediaType("text/csv"))
                    .body(bytes);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    @GetMapping("/export/pdf")
    public ResponseEntity<byte[]> exportPdf() throws Exception {
        Path tmp = Files.createTempFile("financial_report_", ".pdf");
        try {
            ReportExporter.exportFinancialReportPdf(tmp, transactionManager, budgetManager, settingsManager);
            byte[] bytes = Files.readAllBytes(tmp);
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=financial_report.pdf")
                    .contentType(MediaType.APPLICATION_PDF)
                    .body(bytes);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }
}
