package com.expensemanager.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;

public final class DomainDtos {
    private DomainDtos() {}

    public record TransactionRequest(
            @NotNull(message = "Date is required.") LocalDate date,
            @NotBlank(message = "Type is required.") String type,
            @NotBlank(message = "Category is required.") String category,
            String paymentMethod,
            @NotNull(message = "Amount is required.")
            @DecimalMin(value = "0.01", message = "Amount must be greater than zero.")
            BigDecimal amount,
            @NotBlank(message = "Description cannot be empty.")
            @Size(max = 500, message = "Description must be at most 500 characters.")
            String description
    ) {}

    public record BudgetRequest(
            @NotBlank(message = "Category cannot be empty.") String category,
            @Pattern(regexp = "^\\d{4}-\\d{2}$", message = "Month must be in YYYY-MM format.") String month,
            @NotNull(message = "Budget limit is required.")
            @DecimalMin(value = "0.01", message = "Budget limit must be greater than zero.")
            BigDecimal limitAmount
    ) {}

    public record CategoryRequest(
            @NotBlank(message = "Category name cannot be empty.")
            @Size(max = 80) String name,
            @NotBlank(message = "Category type is required.") String type,
            @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "Color must be a 6-digit hex code.") String colorHex
    ) {}

    public record SavingsGoalRequest(
            @NotBlank(message = "Goal name cannot be empty.")
            @Size(max = 120) String name,
            @NotNull(message = "Target amount is required.")
            @DecimalMin(value = "0.01", message = "Target amount must be greater than zero.")
            BigDecimal targetAmount,
            @DecimalMin(value = "0.00", message = "Current amount cannot be negative.")
            BigDecimal currentAmount,
            LocalDate targetDate
    ) {}

    public record ContributeRequest(
            @NotNull(message = "Contribution amount is required.")
            @DecimalMin(value = "0.01", message = "Contribution amount must be greater than zero.")
            BigDecimal amount
    ) {}

    public record RecurringRequest(
            @NotBlank(message = "Type is required.") String type,
            @NotBlank(message = "Category is required.") String category,
            String paymentMethod,
            @NotNull(message = "Amount is required.")
            @DecimalMin(value = "0.01", message = "Amount must be greater than zero.")
            BigDecimal amount,
            @NotBlank(message = "Description cannot be empty.")
            @Size(max = 500) String description,
            @NotBlank(message = "Frequency is required.") String frequency,
            @NotNull(message = "Start date is required.") LocalDate startDate,
            LocalDate endDate
    ) {}

    public record BillReminderRequest(
            @NotBlank(message = "Bill title cannot be empty.")
            @Size(max = 150) String title,
            @NotBlank(message = "Category is required.") String category,
            @NotNull(message = "Bill amount is required.")
            @DecimalMin(value = "0.01", message = "Bill amount must be greater than zero.")
            BigDecimal amount,
            @NotNull(message = "Due date is required.") LocalDate dueDate,
            LocalDate reminderDate
    ) {}

    public record SettingsRequest(
            @NotBlank String currencyCode,
            @NotBlank String currencySymbol,
            @NotBlank String theme,
            @NotBlank String dateFormat,
            @NotBlank @Size(max = 120) String userName
    ) {}
}
