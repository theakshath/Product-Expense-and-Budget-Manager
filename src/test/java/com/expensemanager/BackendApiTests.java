package com.expensemanager;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class BackendApiTests {

    @TempDir
    static Path tempDataDir;

    @BeforeAll
    static void configureTempDataDir() {
        System.setProperty("expense.data.dir", tempDataDir.toAbsolutePath().toString());
    }

    @Autowired
    private MockMvc mockMvc;

    @Test
    void fullApiWorkflowWorksWithBigDecimalAndJsonPersistence() throws Exception {
        // 1. Health check
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        // 2. Empty first launch returns 0
        mockMvc.perform(get("/api/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalIncome").value(0.0))
                .andExpect(jsonPath("$.totalExpenses").value(0.0))
                .andExpect(jsonPath("$.availableBalance").value(0.0));

        // 3. Add Income & Expense
        String today = LocalDate.now().toString();
        mockMvc.perform(post("/api/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"date":"%s","type":"INCOME","category":"Salary","paymentMethod":"Bank Transfer","amount":50000,"description":"Salary"}
                                """.formatted(today)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"date":"%s","type":"EXPENSE","category":"Food","paymentMethod":"UPI","amount":2000,"description":"Groceries"}
                                """.formatted(today)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalIncome").value(50000.0))
                .andExpect(jsonPath("$.totalExpenses").value(2000.0))
                .andExpect(jsonPath("$.availableBalance").value(48000.0));

        // 4. Budget & 4-tier status
        String ym = YearMonth.now().toString();
        mockMvc.perform(post("/api/budgets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"category":"Food","month":"%s","limitAmount":2500}
                                """.formatted(ym)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.items[0].status").value("Approaching limit"));

        // 5. Savings Goal
        mockMvc.perform(post("/api/goals")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Emergency Fund","targetAmount":10000,"currentAmount":2500,"targetDate":"%s"}
                                """.formatted(LocalDate.now().plusMonths(6))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.percentage").value(25.0));

        // 6. Recurring transaction & duplicate prevention
        mockMvc.perform(post("/api/recurring")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"EXPENSE","category":"Bills","paymentMethod":"UPI","amount":999,"description":"Fiber","frequency":"MONTHLY","startDate":"%s"}
                                """.formatted(today)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/recurring/process"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.generatedCount").value(0));

        // 7. Bill Reminder
        mockMvc.perform(post("/api/bills")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Power Bill","category":"Bills","amount":1200,"dueDate":"%s","reminderDate":"%s"}
                                """.formatted(today, today)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$", hasSize(1)));

        // 8. Reports & CSV / PDF export
        mockMvc.perform(get("/api/reports/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryReport", hasSize(greaterThanOrEqualTo(1))));

        mockMvc.perform(get("/api/reports/export/csv"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Groceries")));

        mockMvc.perform(get("/api/reports/export/pdf"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"));
    }
}
