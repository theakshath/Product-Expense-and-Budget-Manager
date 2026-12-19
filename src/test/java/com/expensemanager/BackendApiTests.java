package com.expensemanager;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.time.YearMonth;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BackendApiTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String registerAndGetToken(String name, String email, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"%s","email":"%s","password":"%s"}
                                """.formatted(name, email, password)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken", not(emptyString())))
                .andReturn();
        JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
        return json.get("accessToken").asText();
    }

    @Test
    void unauthenticatedRequestsAreRejected() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/api/dashboard"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/transactions"))
                .andExpect(status().isUnauthorized());
        // Invalid JWT rejected
        mockMvc.perform(get("/api/dashboard").header("Authorization", "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void fullMultiUserWorkflowAndDataIsolation() throws Exception {
        String tokenA = registerAndGetToken("Alice", "alice@example.com", "StrongPass123!");
        String tokenB = registerAndGetToken("Bob", "bob@example.com", "StrongPass123!");

        // Empty dashboard starts at zero
        mockMvc.perform(get("/api/dashboard").header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalIncome").value(0.0))
                .andExpect(jsonPath("$.totalExpenses").value(0.0))
                .andExpect(jsonPath("$.availableBalance").value(0.0));

        // Add Income & Expense for Alice
        String today = LocalDate.now().toString();
        MvcResult incRes = mockMvc.perform(post("/api/transactions")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"date":"%s","type":"INCOME","category":"Salary","paymentMethod":"Bank Transfer","amount":50000,"description":"Salary"}
                                """.formatted(today)))
                .andExpect(status().isCreated())
                .andReturn();
        String aliceTxId = objectMapper.readTree(incRes.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/api/transactions")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"date":"%s","type":"EXPENSE","category":"Food","paymentMethod":"UPI","amount":2000,"description":"Groceries"}
                                """.formatted(today)))
                .andExpect(status().isCreated());

        // Alice sees her totals
        mockMvc.perform(get("/api/dashboard").header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalIncome").value(50000.0))
                .andExpect(jsonPath("$.totalExpenses").value(2000.0))
                .andExpect(jsonPath("$.availableBalance").value(48000.0));

        // Bob's dashboard is completely isolated (still 0) and Bob cannot access/delete Alice's transaction
        mockMvc.perform(get("/api/dashboard").header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalIncome").value(0.0));

        mockMvc.perform(delete("/api/transactions/" + aliceTxId)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());

        // Budget & 4-tier status
        String ym = YearMonth.now().toString();
        MvcResult budgetRes = mockMvc.perform(post("/api/budgets")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"category":"Food","month":"%s","limitAmount":2500}
                                """.formatted(ym)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.items[0].status").value("Approaching limit"))
                .andReturn();
        String aliceBudgetId = objectMapper.readTree(budgetRes.getResponse().getContentAsString()).get("items").get(0).get("id").asText();

        mockMvc.perform(delete("/api/budgets/" + aliceBudgetId)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());

        // Savings Goal
        MvcResult goalRes = mockMvc.perform(post("/api/goals")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Emergency Fund","targetAmount":10000,"currentAmount":2500,"targetDate":"%s"}
                                """.formatted(LocalDate.now().plusMonths(6))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.percentage").value(25.0))
                .andReturn();
        String aliceGoalId = objectMapper.readTree(goalRes.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/api/goals/" + aliceGoalId + "/contribute")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":100}"))
                .andExpect(status().isNotFound());

        // Recurring transaction & idempotency
        MvcResult recRes = mockMvc.perform(post("/api/recurring")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"EXPENSE","category":"Bills","paymentMethod":"UPI","amount":999,"description":"Fiber","frequency":"MONTHLY","startDate":"%s"}
                                """.formatted(today)))
                .andExpect(status().isCreated())
                .andReturn();
        String aliceRecId = objectMapper.readTree(recRes.getResponse().getContentAsString()).get(0).get("id").asText();

        mockMvc.perform(patch("/api/recurring/" + aliceRecId + "/toggle")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/recurring/process")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.generatedCount").value(0));

        // Bill Reminder
        MvcResult billRes = mockMvc.perform(post("/api/bills")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Power Bill","category":"Bills","amount":1200,"dueDate":"%s","reminderDate":"%s"}
                                """.formatted(today, today)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$", hasSize(1)))
                .andReturn();
        String aliceBillId = objectMapper.readTree(billRes.getResponse().getContentAsString()).get(0).get("id").asText();

        mockMvc.perform(patch("/api/bills/" + aliceBillId + "/pay")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());

        // Category isolation
        MvcResult catRes = mockMvc.perform(post("/api/categories")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"AliceCustom\",\"type\":\"EXPENSE\",\"colorHex\":\"#112233\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String aliceCatId = "";
        for (JsonNode c : objectMapper.readTree(catRes.getResponse().getContentAsString())) {
            if ("AliceCustom".equals(c.get("name").asText())) {
                aliceCatId = c.get("id").asText();
            }
        }
        mockMvc.perform(delete("/api/categories/" + aliceCatId)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());

        // Logout invalidates refresh token
        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"alice@example.com\",\"password\":\"StrongPass123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        jakarta.servlet.http.Cookie refreshCookie = loginRes.getResponse().getCookie("refresh_token");
        mockMvc.perform(post("/api/auth/logout").cookie(refreshCookie))
                .andExpect(status().isNoContent());
        mockMvc.perform(post("/api/auth/refresh").cookie(refreshCookie))
                .andExpect(status().isBadRequest());

        // Reports & CSV / PDF export
        mockMvc.perform(get("/api/reports/summary").header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryReport", hasSize(greaterThanOrEqualTo(1))));

        mockMvc.perform(get("/api/reports/export/csv").header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Groceries")));

        mockMvc.perform(get("/api/reports/export/pdf").header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"));

        // Backup export & import round-trip into Bob's account
        MvcResult exportRes = mockMvc.perform(get("/api/backup/export")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andReturn();

        mockMvc.perform(post("/api/backup/import")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(exportRes.getResponse().getContentAsString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactions").value(3));
    }

    @Test
    void legacyJsonDataMigrationPreservesExactTotals() throws Exception {
        java.nio.file.Path dataDir = java.nio.file.Path.of("data");
        if (!java.nio.file.Files.exists(dataDir.resolve("transactions.json"))) {
            return;
        }
        String token = registerAndGetToken("Akshay", "akshay.migration@example.com", "StrongPass123!");

        java.util.Map<String, Object> bundle = new java.util.LinkedHashMap<>();
        bundle.put("settings", objectMapper.readValue(dataDir.resolve("settings.json").toFile(), java.util.Map.class));
        bundle.put("categories", objectMapper.readValue(dataDir.resolve("categories.json").toFile(), java.util.List.class));
        bundle.put("transactions", objectMapper.readValue(dataDir.resolve("transactions.json").toFile(), java.util.List.class));
        bundle.put("budgets", objectMapper.readValue(dataDir.resolve("budgets.json").toFile(), java.util.List.class));
        bundle.put("billReminders", objectMapper.readValue(dataDir.resolve("bill_reminders.json").toFile(), java.util.List.class));
        bundle.put("recurringTransactions", objectMapper.readValue(dataDir.resolve("recurring_transactions.json").toFile(), java.util.List.class));
        bundle.put("savingsGoals", objectMapper.readValue(dataDir.resolve("savings_goals.json").toFile(), java.util.List.class));

        mockMvc.perform(post("/api/backup/import")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(bundle)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transactions").value(3))
                .andExpect(jsonPath("$.budgets").value(1))
                .andExpect(jsonPath("$.billReminders").value(1));

        mockMvc.perform(get("/api/dashboard?month=2026-12")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalIncome").value(30000.0))
                .andExpect(jsonPath("$.totalExpenses").value(22100.0))
                .andExpect(jsonPath("$.availableBalance").value(7900.0))
                .andExpect(jsonPath("$.budgetProgress[0].status").value("Exceeded"))
                .andExpect(jsonPath("$.settings.userName").value("Akshay"));
    }

    @Test
    void backupExportRestoreAndErrorHandling() throws Exception {
        String tokenA = registerAndGetToken("Backup Owner A", "backup.a@example.com", "StrongPass123!");
        String tokenB = registerAndGetToken("Backup Clean B", "backup.b@example.com", "StrongPass123!");
        String today = LocalDate.now().toString();
        String ym = YearMonth.now().toString();

        // 1. Create records in Account A (custom category, settings, tx, budget, goal, bill)
        mockMvc.perform(put("/api/settings")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currencyCode\":\"USD\",\"currencySymbol\":\"$\",\"theme\":\"Light\",\"dateFormat\":\"yyyy-MM-dd\",\"userName\":\"Owner A\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/categories")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Hobbies\",\"type\":\"EXPENSE\",\"colorHex\":\"#22AA88\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/transactions")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"date\":\"%s\",\"type\":\"INCOME\",\"category\":\"Salary\",\"paymentMethod\":\"Bank Transfer\",\"amount\":12000,\"description\":\"Bonus\"}".formatted(today)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/transactions")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"date\":\"%s\",\"type\":\"EXPENSE\",\"category\":\"Hobbies\",\"paymentMethod\":\"Card\",\"amount\":1500,\"description\":\"Camera\"}".formatted(today)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/budgets")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"category\":\"Hobbies\",\"month\":\"%s\",\"limitAmount\":2000}".formatted(ym)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/goals")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Trip\",\"targetAmount\":5000,\"currentAmount\":1000}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/bills")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Gym\",\"category\":\"Others\",\"amount\":750,\"dueDate\":\"%s\"}".formatted(today)))
                .andExpect(status().isCreated());

        // 2 & 3. Export JSON backup from Account A and verify contents
        MvcResult exportRes = mockMvc.perform(get("/api/backup/export")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.settings.currencyCode").value("USD"))
                .andExpect(jsonPath("$.transactions", hasSize(2)))
                .andExpect(jsonPath("$.budgets", hasSize(1)))
                .andExpect(jsonPath("$.savingsGoals", hasSize(1)))
                .andExpect(jsonPath("$.billReminders", hasSize(1)))
                .andReturn();
        String backupJson = exportRes.getResponse().getContentAsString();

        // 4 & 5. Import into clean Account B
        mockMvc.perform(post("/api/backup/import")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(backupJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categories").value(1))
                .andExpect(jsonPath("$.transactions").value(2))
                .andExpect(jsonPath("$.budgets").value(1))
                .andExpect(jsonPath("$.savingsGoals").value(1))
                .andExpect(jsonPath("$.billReminders").value(1));

        // 6. Verify exact totals & settings in Account B
        mockMvc.perform(get("/api/dashboard?month=" + ym)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalIncome").value(12000.0))
                .andExpect(jsonPath("$.totalExpenses").value(1500.0))
                .andExpect(jsonPath("$.availableBalance").value(10500.0))
                .andExpect(jsonPath("$.settings.currencyCode").value("USD"));

        // 7. Account A remains completely unaffected
        mockMvc.perform(get("/api/dashboard?month=" + ym)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalIncome").value(12000.0))
                .andExpect(jsonPath("$.totalExpenses").value(1500.0));

        // 8. Malformed JSON & invalid backup data rejected cleanly
        mockMvc.perform(post("/api/backup/import")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalid-json"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/backup/import")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"transactions\":[{\"amount\":-50,\"date\":\"2026-12-18\",\"type\":\"EXPENSE\",\"category\":\"Food\",\"description\":\"Bad\"}]}"))
                .andExpect(status().isBadRequest());

        // 9. Duplicate import is idempotent (0 new records created)
        mockMvc.perform(post("/api/backup/import")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(backupJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categories").value(0))
                .andExpect(jsonPath("$.transactions").value(0))
                .andExpect(jsonPath("$.budgets").value(0))
                .andExpect(jsonPath("$.savingsGoals").value(0))
                .andExpect(jsonPath("$.billReminders").value(0));
    }
}
