package com.expensemanager.manager;

import com.expensemanager.model.Transaction;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Pure Core Java report exporter supporting CSV and valid PDF 1.4 documents
 * without any external dependencies.
 */
public class ReportExporter {

    private ReportExporter() {
    }

    public static void exportTransactionsCsv(Path target, TransactionManager tm, SettingsManager sm) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("Date,Type,Category,Payment Method,Amount,Description\n");
        for (Transaction t : tm.getAllTransactions()) {
            sb.append(csvCell(sm.formatDate(t.getDate()))).append(",")
              .append(csvCell(t.getType().getDisplayName())).append(",")
              .append(csvCell(t.getCategory())).append(",")
              .append(csvCell(t.getPaymentMethod())).append(",")
              .append(String.format("%.2f", t.getAmount())).append(",")
              .append(csvCell(t.getDescription())).append("\n");
        }
        Files.writeString(target, sb.toString(), StandardCharsets.UTF_8);
    }

    public static void exportSummaryCsv(Path target, TransactionManager tm, BudgetManager bm) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("Section,Key,Value\n");
        sb.append("Overview,Total Income,").append(String.format("%.2f", tm.getTotalIncome())).append("\n");
        sb.append("Overview,Total Expenses,").append(String.format("%.2f", tm.getTotalExpenses())).append("\n");
        sb.append("Overview,Available Balance,").append(String.format("%.2f", tm.getAvailableBalance())).append("\n");

        for (Map.Entry<YearMonth, double[]> e : tm.getMonthlyIncomeAndExpenses(12).entrySet()) {
            sb.append("Monthly Income,").append(e.getKey()).append(",").append(String.format("%.2f", e.getValue()[0])).append("\n");
            sb.append("Monthly Expense,").append(e.getKey()).append(",").append(String.format("%.2f", e.getValue()[1])).append("\n");
        }
        for (Map.Entry<String, Double> e : tm.getExpenseByCategory().entrySet()) {
            sb.append("Category Expense,").append(csvCell(e.getKey())).append(",").append(String.format("%.2f", e.getValue())).append("\n");
        }
        YearMonth nowYm = YearMonth.now();
        sb.append("Budget,").append(nowYm).append(" Total Budget,").append(String.format("%.2f", bm.getTotalBudgetForMonth(nowYm))).append("\n");
        sb.append("Budget,").append(nowYm).append(" Amount Spent,").append(String.format("%.2f", bm.getTotalSpentAgainstBudgets(nowYm))).append("\n");
        Files.writeString(target, sb.toString(), StandardCharsets.UTF_8);
    }

    public static void exportFinancialReportPdf(Path target, TransactionManager tm,
                                                BudgetManager bm, SettingsManager sm) throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add("PERSONAL EXPENSE AND BUDGET MANAGER - FINANCIAL REPORT");
        lines.add("Currency: " + sm.getSettings().getCurrencyCode() + " | Generated: " + java.time.LocalDate.now());
        lines.add("----------------------------------------------------------------------");
        lines.add(String.format("Total Income:       %.2f", tm.getTotalIncome()));
        lines.add(String.format("Total Expenses:     %.2f", tm.getTotalExpenses()));
        lines.add(String.format("Available Balance:  %.2f", tm.getAvailableBalance()));
        YearMonth nowYm = YearMonth.now();
        lines.add(String.format("Monthly Budget (%s): %.2f | Spent: %.2f",
                nowYm, bm.getTotalBudgetForMonth(nowYm), bm.getTotalSpentAgainstBudgets(nowYm)));
        lines.add("");
        lines.add("CATEGORY-WISE EXPENSE SUMMARY:");
        Map<String, Double> byCat = tm.getExpenseByCategory();
        if (byCat.isEmpty()) {
            lines.add("  (No expense transactions recorded)");
        } else {
            for (Map.Entry<String, Double> e : byCat.entrySet()) {
                lines.add(String.format("  - %-20s %.2f", e.getKey(), e.getValue()));
            }
        }
        lines.add("");
        lines.add("RECENT TRANSACTIONS (up to 25):");
        List<Transaction> recent = tm.getRecentTransactions(25);
        if (recent.isEmpty()) {
            lines.add("  (No transactions recorded)");
        } else {
            for (Transaction t : recent) {
                lines.add(String.format("  %s | %-7s | %-12s | %10.2f | %s",
                        t.getDate(), t.getType().getDisplayName(), t.getCategory(),
                        t.getAmount(), truncate(t.getDescription(), 28)));
            }
        }
        writeSimplePdf(target, lines);
    }

    private static void writeSimplePdf(Path target, List<String> lines) throws IOException {
        StringBuilder stream = new StringBuilder();
        stream.append("BT\n/F1 10 Tf\n50 760 Td\n14 TL\n");
        int maxLines = Math.min(lines.size(), 48);
        for (int i = 0; i < maxLines; i++) {
            String safe = pdfEscape(lines.get(i));
            stream.append("(").append(safe).append(") Tj\nT*\n");
        }
        stream.append("ET\n");
        byte[] streamBytes = stream.toString().getBytes(StandardCharsets.ISO_8859_1);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        List<Integer> offsets = new ArrayList<>();
        writeAscii(out, "%PDF-1.4\n");

        offsets.add(out.size());
        writeAscii(out, "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n");

        offsets.add(out.size());
        writeAscii(out, "2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n");

        offsets.add(out.size());
        writeAscii(out, "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] "
                + "/Contents 5 0 R /Resources << /Font << /F1 4 0 R >> >> >>\nendobj\n");

        offsets.add(out.size());
        writeAscii(out, "4 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Courier >>\nendobj\n");

        offsets.add(out.size());
        writeAscii(out, "5 0 obj\n<< /Length " + streamBytes.length + " >>\nstream\n");
        out.write(streamBytes);
        writeAscii(out, "\nendstream\nendobj\n");

        int xrefOffset = out.size();
        writeAscii(out, "xref\n0 6\n0000000000 65535 f \n");
        for (int off : offsets) {
            writeAscii(out, String.format("%010d 00000 n \n", off));
        }
        writeAscii(out, "trailer\n<< /Size 6 /Root 1 0 R >>\nstartxref\n" + xrefOffset + "\n%%EOF\n");
        Files.write(target, out.toByteArray());
    }

    private static void writeAscii(ByteArrayOutputStream out, String text) throws IOException {
        out.write(text.getBytes(StandardCharsets.ISO_8859_1));
    }

    private static String pdfEscape(String s) {
        return s.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)")
                .replaceAll("[^\\x20-\\x7E]", "?");
    }

    private static String csvCell(String s) {
        if (s == null) return "\"\"";
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max - 3) + "...";
    }
}
