package com.expensemanager.api;

import com.expensemanager.manager.BudgetManager;
import com.expensemanager.manager.CategoryManager;
import com.expensemanager.manager.TransactionManager;
import com.expensemanager.model.Category;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/categories")
public class CategoryController {
    private final CategoryManager categoryManager;
    private final TransactionManager transactionManager;
    private final BudgetManager budgetManager;

    public CategoryController(CategoryManager categoryManager,
                              TransactionManager transactionManager,
                              BudgetManager budgetManager) {
        this.categoryManager = categoryManager;
        this.transactionManager = transactionManager;
        this.budgetManager = budgetManager;
    }

    @GetMapping
    public List<Map<String, Object>> list() {
        List<Map<String, Object>> result = new ArrayList<>();
        for (Category c : categoryManager.getAllCategories()) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.getId());
            m.put("name", c.getName());
            m.put("type", c.getType());
            m.put("colorHex", c.getColorHex());
            m.put("defaultCategory", c.isDefaultCategory());
            m.put("transactionCount", transactionManager.countByCategory(c.getName()));
            m.put("budgetCount", budgetManager.countByCategory(c.getName()));
            result.add(m);
        }
        return result;
    }

    @PostMapping
    public ResponseEntity<?> create(@RequestBody Map<String, Object> body) {
        String name = String.valueOf(body.getOrDefault("name", "")).trim();
        String type = String.valueOf(body.getOrDefault("type", "EXPENSE")).trim();
        String colorHex = String.valueOf(body.getOrDefault("colorHex", "#20A477")).trim();
        boolean added = categoryManager.addCategory(name, type, colorHex);
        if (!added) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "Category '" + name + "' already exists."));
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(list());
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> update(@PathVariable String id, @RequestBody Map<String, Object> body) {
        Category existing = categoryManager.getAllCategories().stream()
                .filter(c -> c.getId().equals(id))
                .findFirst()
                .orElse(null);
        if (existing == null) return ResponseEntity.notFound().build();

        String oldName = existing.getName();
        String newName = String.valueOf(body.getOrDefault("name", oldName)).trim();
        String type = String.valueOf(body.getOrDefault("type", existing.getType())).trim();
        String colorHex = String.valueOf(body.getOrDefault("colorHex", existing.getColorHex())).trim();

        boolean updated = categoryManager.updateCategory(id, newName, type, colorHex);
        if (!updated) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "Another category with that name already exists."));
        }
        if (!oldName.equalsIgnoreCase(newName)) {
            transactionManager.renameCategoryInTransactions(oldName, newName);
            budgetManager.renameCategoryInBudgets(oldName, newName);
        }
        return ResponseEntity.ok(list());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable String id) {
        Category existing = categoryManager.getAllCategories().stream()
                .filter(c -> c.getId().equals(id))
                .findFirst()
                .orElse(null);
        if (existing == null) return ResponseEntity.notFound().build();

        int txCount = transactionManager.countByCategory(existing.getName());
        int bCount = budgetManager.countByCategory(existing.getName());
        if (txCount > 0 || bCount > 0) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "Cannot delete '" + existing.getName() + "' while used by "
                            + txCount + " transaction(s) and " + bCount + " budget(s)."));
        }
        categoryManager.deleteCategory(id);
        return ResponseEntity.noContent().build();
    }
}
