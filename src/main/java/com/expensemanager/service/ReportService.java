package com.expensemanager.service;

import com.expensemanager.api.MoneyUtil;
import com.expensemanager.entity.*;
import com.expensemanager.manager.FinancialInsightsEngine.HealthScoreResult;
import com.expensemanager.repository.*;
import com.lowagie.text.Document;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

@Service
public class ReportService {
    private final TransactionRepository transactionRepository;
    private final BudgetRepository budgetRepository;
    private final CategoryRepository categoryRepository;
    private final BillReminderRepository billRepository;
    private final TransactionService transactionService;
    private final BudgetService budgetService;
    private final SettingsService settingsService;
    private final InsightsService insightsService;

    public ReportService(TransactionRepository transactionRepository,
                         BudgetRepository budgetRepository,
                         CategoryRepository categoryRepository,
                         BillReminderRepository billRepository,
                         TransactionService transactionService,
                         BudgetService budgetService,
                         SettingsService settingsService,
                         InsightsService insightsService) {
        this.transactionRepository = transactionRepository;
        this.budgetRepository = budgetRepository;
        this.categoryRepository = categoryRepository;
        this.billRepository = billRepository;
        this.transactionService = transactionService;
        this.budgetService = budgetService;
        this.settingsService = settingsService;
        this.insightsService = insightsService;
    }

    @Transactional
    public Map<String, Object> summary(UserEntity user) {
        UUID userId = user.getId();
        List<TransactionEntity> txs = transactionRepository.findAllByUserIdWithCategory(userId);
        List<BudgetEntity> allBudgets = budgetRepository.findAllByUserIdWithCategory(userId);
        YearMonth nowYm = YearMonth.now();
        List<BudgetEntity> monthBudgets = budgetRepository.findAllByUserIdAndBudgetMonthWithCategory(userId, nowYm.toString());
        List<BillReminderEntity> bills = billRepository.findAllByUserIdWithCategory(userId);
        UserSettingsEntity settings = settingsService.getOrCreate(user);

        Map<String, String> colorByCat = new HashMap<>();
        for (CategoryEntity c : categoryRepository.findAllByUserIdOrderByDefaultCategoryDescNameAsc(userId)) {
            colorByCat.put(c.getName(), c.getColorHex());
        }

        List<Map<String, Object>> daily = new ArrayList<>();
        for (Map.Entry<LocalDate, BigDecimal> e : transactionService.dailyExpenseSummary(txs).entrySet()) {
            daily.add(Map.of("date", e.getKey().toString(), "amount", e.getValue().setScale(2, RoundingMode.HALF_UP)));
        }

        List<Map<String, Object>> weekly = new ArrayList<>();
        for (Map.Entry<String, BigDecimal> e : transactionService.weeklyExpenseSummary(txs).entrySet()) {
            weekly.add(Map.of("week", e.getKey(), "amount", e.getValue().setScale(2, RoundingMode.HALF_UP)));
        }

        List<Map<String, Object>> monthly = new ArrayList<>();
        for (Map.Entry<YearMonth, BigDecimal> e : transactionService.monthlyExpenseSummary(txs).entrySet()) {
            monthly.add(Map.of("month", e.getKey().toString(), "amount", e.getValue().setScale(2, RoundingMode.HALF_UP)));
        }

        Map<String, BigDecimal> byCat = transactionService.expenseByCategory(txs);
        BigDecimal totalCat = byCat.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);

        List<Map<String, Object>> categoryReport = new ArrayList<>();
        for (Map.Entry<String, BigDecimal> e : byCat.entrySet()) {
            BigDecimal amt = e.getValue().setScale(2, RoundingMode.HALF_UP);
            categoryReport.add(Map.of(
                    "category", e.getKey(),
                    "amount", amt,
                    "percentage", MoneyUtil.pct(amt, totalCat),
                    "colorHex", colorByCat.getOrDefault(e.getKey(), "#64748B")
            ));
        }

        List<Map<String, Object>> budgetUtil = new ArrayList<>();
        for (BudgetEntity b : allBudgets) {
            YearMonth ym = YearMonth.parse(b.getBudgetMonth());
            BigDecimal limit = b.getLimitAmount().setScale(2, RoundingMode.HALF_UP);
            BigDecimal spent = budgetService.getSpentAmount(userId, b.getCategory().getId(), ym);
            BigDecimal pct = MoneyUtil.pct(spent, limit);
            budgetUtil.add(Map.of(
                    "month", b.getBudgetMonth(),
                    "category", b.getCategory().getName(),
                    "limitAmount", limit,
                    "spent", spent,
                    "remaining", limit.subtract(spent),
                    "percentage", pct,
                    "status", budgetService.resolveStatus(pct).getLabel()
            ));
        }

        List<Map<String, Object>> incomeVsExpense = new ArrayList<>();
        for (Map.Entry<YearMonth, BigDecimal[]> e : transactionService.monthlyIncomeAndExpenses(txs, 12).entrySet()) {
            incomeVsExpense.add(Map.of(
                    "month", e.getKey().toString(),
                    "income", e.getValue()[0],
                    "expense", e.getValue()[1]
            ));
        }

        HealthScoreResult hs = insightsService.calculateHealthScore(userId, txs, allBudgets, monthBudgets, bills);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("daily", daily);
        res.put("weekly", weekly);
        res.put("monthly", monthly);
        res.put("categoryReport", categoryReport);
        res.put("budgetUtilization", budgetUtil);
        res.put("incomeVsExpense", incomeVsExpense);
        res.put("insights", insightsService.generateInsights(userId, txs, monthBudgets, settings));
        res.put("healthScore", Map.of("score", hs.score(), "rating", hs.rating(), "factors", hs.factors()));
        return res;
    }

    @Transactional
    public byte[] exportCsv(UserEntity user) {
        List<TransactionEntity> txs = transactionRepository.findAllByUserIdWithCategory(user.getId());
        UserSettingsEntity settings = settingsService.getOrCreate(user);

        StringBuilder sb = new StringBuilder();
        sb.append("Date,Type,Category,Payment Method,Amount,Description\n");
        for (TransactionEntity t : txs) {
            sb.append(csvCell(SettingsService.formatDate(settings, t.getTxDate()))).append(",")
              .append(csvCell(t.getType().getDisplayName())).append(",")
              .append(csvCell(t.getCategory().getName())).append(",")
              .append(csvCell(t.getPaymentMethod())).append(",")
              .append(t.getAmount().setScale(2, RoundingMode.HALF_UP)).append(",")
              .append(csvCell(t.getDescription())).append("\n");
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    @Transactional
    public byte[] exportPdf(UserEntity user) {
        UUID userId = user.getId();
        List<TransactionEntity> txs = transactionRepository.findAllByUserIdWithCategory(userId);
        UserSettingsEntity settings = settingsService.getOrCreate(user);

        BigDecimal totalIncome = transactionService.sumTotalIncome(txs);
        BigDecimal totalExpenses = transactionService.sumTotalExpenses(txs);
        BigDecimal balance = totalIncome.subtract(totalExpenses);

        YearMonth nowYm = YearMonth.now();
        List<BudgetEntity> monthBudgets = budgetRepository.findAllByUserIdAndBudgetMonthWithCategory(userId, nowYm.toString());
        BigDecimal totalBudget = monthBudgets.stream().map(BudgetEntity::getLimitAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal budgetSpent = monthBudgets.stream()
                .map(b -> budgetService.getSpentAmount(userId, b.getCategory().getId(), nowYm))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 36, 36, 40, 36);
        PdfWriter.getInstance(doc, out);
        doc.open();

        Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, new Color(16, 185, 129));
        Font subFont = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.GRAY);
        Font sectionFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, Color.DARK_GRAY);
        Font bodyFont = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.BLACK);
        Font headerFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.WHITE);

        doc.add(new Paragraph("Personal Expense & Budget Manager — Financial Report", titleFont));
        doc.add(new Paragraph("Account: " + user.getFullName() + " (" + user.getEmail() + ") | Currency: "
                + settings.getCurrencyCode() + " | Generated: " + LocalDate.now(), subFont));
        doc.add(new Paragraph(" "));

        doc.add(new Paragraph("Overview", sectionFont));
        doc.add(new Paragraph(String.format("Total Income: %s %.2f   |   Total Expenses: %s %.2f   |   Available Balance: %s %.2f",
                settings.getCurrencyCode(), totalIncome, settings.getCurrencyCode(), totalExpenses,
                settings.getCurrencyCode(), balance), bodyFont));
        doc.add(new Paragraph(String.format("Monthly Budget (%s): %s %.2f   |   Budget Spent: %s %.2f",
                nowYm, settings.getCurrencyCode(), totalBudget, settings.getCurrencyCode(), budgetSpent), bodyFont));
        doc.add(new Paragraph(" "));

        doc.add(new Paragraph("Category-wise Expense Summary", sectionFont));
        Map<String, BigDecimal> byCat = transactionService.expenseByCategory(txs);
        if (byCat.isEmpty()) {
            doc.add(new Paragraph("No expense transactions recorded.", bodyFont));
        } else {
            PdfPTable catTable = new PdfPTable(2);
            catTable.setWidthPercentage(60);
            catTable.setSpacingBefore(6);
            addHeaderCell(catTable, "Category", headerFont);
            addHeaderCell(catTable, "Amount (" + settings.getCurrencyCode() + ")", headerFont);
            for (Map.Entry<String, BigDecimal> e : byCat.entrySet()) {
                catTable.addCell(new Phrase(e.getKey(), bodyFont));
                catTable.addCell(new Phrase(e.getValue().setScale(2, RoundingMode.HALF_UP).toString(), bodyFont));
            }
            doc.add(catTable);
        }
        doc.add(new Paragraph(" "));

        doc.add(new Paragraph("Recent Transactions (up to 25)", sectionFont));
        if (txs.isEmpty()) {
            doc.add(new Paragraph("No transactions recorded.", bodyFont));
        } else {
            PdfPTable txTable = new PdfPTable(new float[]{2.2f, 1.8f, 2.4f, 2.2f, 2.0f, 4.0f});
            txTable.setWidthPercentage(100);
            txTable.setSpacingBefore(6);
            for (String h : List.of("Date", "Type", "Category", "Method", "Amount", "Description")) {
                addHeaderCell(txTable, h, headerFont);
            }
            int limit = Math.min(25, txs.size());
            for (int i = 0; i < limit; i++) {
                TransactionEntity t = txs.get(i);
                txTable.addCell(new Phrase(t.getTxDate().toString(), bodyFont));
                txTable.addCell(new Phrase(t.getType().getDisplayName(), bodyFont));
                txTable.addCell(new Phrase(t.getCategory().getName(), bodyFont));
                txTable.addCell(new Phrase(t.getPaymentMethod(), bodyFont));
                txTable.addCell(new Phrase(t.getAmount().setScale(2, RoundingMode.HALF_UP).toString(), bodyFont));
                txTable.addCell(new Phrase(t.getDescription(), bodyFont));
            }
            doc.add(txTable);
        }

        doc.close();
        return out.toByteArray();
    }

    private static void addHeaderCell(PdfPTable table, String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBackgroundColor(new Color(15, 23, 42));
        cell.setPadding(5);
        table.addCell(cell);
    }

    private static String csvCell(String s) {
        if (s == null) return "\"\"";
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }
}
