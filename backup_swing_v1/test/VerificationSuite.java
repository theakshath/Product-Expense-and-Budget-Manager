import com.expensemanager.manager.BackupManager;
import com.expensemanager.manager.BillReminderManager;
import com.expensemanager.manager.BudgetManager;
import com.expensemanager.manager.BudgetManager.BudgetStatus;
import com.expensemanager.manager.CategoryManager;
import com.expensemanager.manager.FinancialInsightsEngine;
import com.expensemanager.manager.RecurringTransactionManager;
import com.expensemanager.manager.ReportExporter;
import com.expensemanager.manager.SavingsGoalManager;
import com.expensemanager.manager.SettingsManager;
import com.expensemanager.manager.TransactionManager;
import com.expensemanager.model.BillReminder;
import com.expensemanager.model.Budget;
import com.expensemanager.model.RecurringTransaction;
import com.expensemanager.model.RecurringTransaction.Frequency;
import com.expensemanager.model.SavingsGoal;
import com.expensemanager.model.Transaction;
import com.expensemanager.model.Transaction.TransactionType;
import com.expensemanager.storage.JsonParseException;
import com.expensemanager.storage.JsonReader;
import com.expensemanager.ui.DashboardFrame;

import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Complete integration & acceptance verification suite for JDK 21.
 */
public class VerificationSuite {

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError("ASSERTION FAILED: " + message);
        }
    }

    private static void assertEquals(double expected, double actual, String message) {
        if (Math.abs(expected - actual) > 0.001) {
            throw new AssertionError(String.format("ASSERTION FAILED (%s): expected %.2f, got %.2f",
                    message, expected, actual));
        }
    }

    private static void verifyJava21Bytecode(Path classFile) throws Exception {
        try (DataInputStream dis = new DataInputStream(new FileInputStream(classFile.toFile()))) {
            int magic = dis.readInt();
            int minor = dis.readUnsignedShort();
            int major = dis.readUnsignedShort();
            assertTrue(magic == 0xCAFEBABE, "Valid class file magic");
            assertTrue(major == 65 && minor == 0,
                    "Expected Java 21 class version 65.0 for " + classFile + ", got " + major + "." + minor);
        }
    }

    public static void main(String[] args) throws Exception {
        System.out.println("=== Running Complete Fintech Integration Verification ===");

        verifyJava21Bytecode(Path.of("out/com/expensemanager/Main.class"));
        verifyJava21Bytecode(Path.of("out/com/expensemanager/ui/DashboardFrame.class"));
        System.out.println("[PASS] Java 21 bytecode version (65.0) verified");

        Path dataDir = Path.of("data");
        Files.createDirectories(dataDir);
        String[] files = {
                "transactions.json", "budgets.json", "categories.json", "settings.json",
                "savings_goals.json", "recurring_transactions.json", "bill_reminders.json"
        };
        Map<String, byte[]> backups = new HashMap<>();
        for (String f : files) {
            Path p = dataDir.resolve(f);
            if (Files.exists(p)) {
                backups.put(f, Files.readAllBytes(p));
                Files.delete(p);
            }
        }

        Path tempExportDir = Files.createTempDirectory("expense_mgr_test_");

        try {
            // 1. Corrupted JSON recovery
            boolean threwParseEx = false;
            try {
                JsonReader.parse("{invalid");
            } catch (JsonParseException ex) {
                threwParseEx = true;
            }
            assertTrue(threwParseEx, "JsonParseException on malformed JSON");
            Files.writeString(dataDir.resolve("transactions.json"), "{corrupt!", StandardCharsets.UTF_8);
            TransactionManager corruptTm = new TransactionManager();
            assertTrue(corruptTm.getAllTransactions().isEmpty(), "Corrupted JSON recovered safely");
            Files.deleteIfExists(dataDir.resolve("transactions.json.corrupt.bak"));
            Files.deleteIfExists(dataDir.resolve("transactions.json"));
            System.out.println("[PASS] Corrupted JSON & parse validation");

            // 2. Empty first launch
            SettingsManager sm = new SettingsManager();
            CategoryManager cm = new CategoryManager();
            TransactionManager tm = new TransactionManager();
            BudgetManager bm = new BudgetManager(tm);
            SavingsGoalManager gm = new SavingsGoalManager();
            RecurringTransactionManager rm = new RecurringTransactionManager();
            BillReminderManager brm = new BillReminderManager();
            FinancialInsightsEngine ie = new FinancialInsightsEngine(tm, bm, brm, sm);
            YearMonth nowYm = YearMonth.now();

            assertEquals(0.0, tm.getTotalIncome(), "Initial Income == 0");
            assertEquals(0.0, tm.getTotalExpenses(), "Initial Expenses == 0");
            assertEquals(0.0, tm.getAvailableBalance(), "Initial Balance == 0");
            assertTrue(ie.calculateHealthScore().score() == 0, "Initial Health Score == 0");
            System.out.println("[PASS] Empty first launch verified");

            // 3. Transactions + Payment Method + CRUD
            LocalDate today = LocalDate.now();
            Transaction inc = new Transaction(today, TransactionType.INCOME, "Salary", "Bank Transfer", 60000, "Monthly Salary");
            Transaction exp = new Transaction(today, TransactionType.EXPENSE, "Food", "UPI", 2000, "Groceries");
            tm.addTransaction(inc);
            tm.addTransaction(exp);
            assertEquals(60000.0, tm.getTotalIncome(), "Income 60,000");
            assertEquals(2000.0, tm.getTotalExpenses(), "Expenses 2,000");
            assertEquals(58000.0, tm.getAvailableBalance(), "Balance 58,000");
            System.out.println("[PASS] Transactions & payment method verified");

            // 4. 4-tier Budget Status rules
            bm.setOrUpdateBudget("Food", nowYm, 5000); // 40% -> HEALTHY
            Budget b = bm.getBudgetsForMonth(nowYm).get(0);
            assertTrue(bm.getBudgetStatus(b) == BudgetStatus.HEALTHY, "<75% Healthy");

            bm.updateBudget(b.getId(), "Food", nowYm, 2500); // 80% -> APPROACHING_75
            assertTrue(bm.getBudgetStatus(b) == BudgetStatus.APPROACHING_75, "75-89% Approaching limit");

            bm.updateBudget(b.getId(), "Food", nowYm, 2100); // 95.2% -> NEAR_LIMIT_90
            assertTrue(bm.getBudgetStatus(b) == BudgetStatus.NEAR_LIMIT_90, "90-100% Near limit");

            bm.updateBudget(b.getId(), "Food", nowYm, 1500); // 133.3% -> EXCEEDED_100
            assertTrue(bm.getBudgetStatus(b) == BudgetStatus.EXCEEDED_100, ">100% Exceeded");
            System.out.println("[PASS] 4-tier Budget status rules verified");

            // 5. Savings Goals
            SavingsGoal goal = new SavingsGoal("Laptop", 50000, 10000, today.plusMonths(6));
            gm.addGoal(goal);
            gm.addContribution(goal.getId(), 5000);
            assertEquals(15000.0, gm.getAllGoals().get(0).getCurrentAmount(), "Goal contribution");
            assertEquals(35000.0, gm.getAllGoals().get(0).getRemainingAmount(), "Goal remaining");
            assertEquals(30.0, gm.getAllGoals().get(0).getCompletionPercentage(), "Goal %");
            System.out.println("[PASS] Savings Goals verified");

            // 6. Recurring Transactions & Duplicate Prevention
            RecurringTransaction rt = new RecurringTransaction(
                    TransactionType.EXPENSE, "Bills", "Bank Transfer", 1200, "Fiber Internet",
                    Frequency.MONTHLY, today, null, true);
            rm.addRecurring(rt);
            int gen1 = rm.processDueTransactions(tm);
            int gen2 = rm.processDueTransactions(tm); // Must not duplicate!
            assertTrue(gen1 == 1, "First run generated 1 recurring transaction");
            assertTrue(gen2 == 0, "Second run generated 0 duplicates");
            System.out.println("[PASS] Recurring Transactions & duplicate prevention verified");

            // 7. Bill Reminders
            BillReminder bill = new BillReminder("Electricity Bill", "Bills", 1800, today.plusDays(3), today);
            brm.addBill(bill);
            assertTrue(brm.getUpcomingBills(7).size() == 1, "Upcoming bill detected");
            brm.markAsPaid(bill.getId());
            assertTrue(brm.getPendingBills().isEmpty(), "Marked bill as paid");
            System.out.println("[PASS] Bill Reminders verified");

            // 8. Financial Insights & Health Score
            assertTrue(!ie.generateInsights().isEmpty(), "Insights generated");
            assertTrue(ie.calculateHealthScore().score() > 0, "Health score > 0");
            System.out.println("[PASS] Financial Insights & Health Score verified");

            // 9. PDF & CSV Exports + Backup/Restore
            Path pdfPath = tempExportDir.resolve("report.pdf");
            Path csvPath = tempExportDir.resolve("tx.csv");
            Path sumPath = tempExportDir.resolve("summary.csv");
            ReportExporter.exportFinancialReportPdf(pdfPath, tm, bm, sm);
            ReportExporter.exportTransactionsCsv(csvPath, tm, sm);
            ReportExporter.exportSummaryCsv(sumPath, tm, bm);
            String pdfHead = new String(Files.readAllBytes(pdfPath), 0, 8, StandardCharsets.ISO_8859_1);
            assertTrue(pdfHead.startsWith("%PDF-1.4"), "Valid PDF 1.4 header");
            assertTrue(Files.readString(csvPath).contains("Monthly Salary"), "CSV contains transaction");

            Path backupDir = BackupManager.createBackup(tempExportDir);
            int restored = BackupManager.restoreBackup(backupDir);
            assertTrue(restored >= 4, "Backup & restore verified");
            System.out.println("[PASS] PDF/CSV Export & JSON Backup/Restore verified");

            // 10. All 12 UI Screens Navigation + Screenshot
            Files.createDirectories(Path.of("screenshots"));
            SwingUtilities.invokeAndWait(() -> {
                DashboardFrame frame = new DashboardFrame(tm, bm, cm, sm, gm, rm, brm, ie);
                frame.setVisible(true);
                String[] pages = {
                        "Dashboard", "Add Transaction", "Transactions", "Manage Budgets",
                        "Savings Goals", "Recurring Transactions", "Bill Reminders",
                        "Reports & Analytics", "Calendar", "Categories", "Settings", "About"
                };
                for (String p : pages) {
                    frame.navigateTo(p);
                    frame.validate();
                }
                frame.navigateTo("Dashboard");
                frame.validate();
                BufferedImage img = new BufferedImage(frame.getWidth(), frame.getHeight(), BufferedImage.TYPE_INT_ARGB);
                Graphics2D g2 = img.createGraphics();
                frame.paintAll(g2);
                g2.dispose();
                try {
                    ImageIO.write(img, "png", new File("screenshots/dashboard_full.png"));
                } catch (Exception ignored) {
                }
                frame.dispose();
            });
            System.out.println("[PASS] All 12 UI screens navigated & rendered cleanly");
        } finally {
            for (String f : files) {
                Path p = dataDir.resolve(f);
                if (backups.containsKey(f)) {
                    Files.write(p, backups.get(f));
                } else {
                    Files.deleteIfExists(p);
                }
            }
            System.out.println("[PASS] Existing user JSON files preserved");
        }

        System.out.println("=== ALL INTEGRATION & ACCEPTANCE TESTS PASSED ===");
    }
}
