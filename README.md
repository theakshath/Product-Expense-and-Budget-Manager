# Personal Expense and Budget Manager

A complete, object-oriented Java desktop application built using **Java JDK 21**, **Java Swing**, **Java AWT**, **Java 2D**, and **pure Core Java JSON file storage** (zero external libraries or databases).

## Technology Stack

- **Language:** Java JDK 21
- **UI Framework:** Java Swing & Java AWT
- **Charts & Vector Icons:** Custom Java 2D (`Graphics2D`)
- **Data Storage:** Local JSON files (`data/transactions.json`, `data/budgets.json`, `data/categories.json`, `data/settings.json`) via custom `JsonReader`, `JsonWriter`, and `JsonStorage` classes.

## Project Structure

```text
src/
└── com/expensemanager/
    ├── Main.java
    ├── model/
    │   ├── FinancialRecord.java
    │   ├── Transaction.java
    │   ├── Budget.java
    │   ├── Category.java
    │   └── AppSettings.java
    ├── storage/
    │   ├── DataStorage.java
    │   ├── JsonParseException.java
    │   ├── JsonReader.java
    │   ├── JsonWriter.java
    │   └── JsonStorage.java
    ├── manager/
    │   ├── DataChangeListener.java
    │   ├── TransactionManager.java
    │   ├── BudgetManager.java
    │   ├── CategoryManager.java
    │   └── SettingsManager.java
    └── ui/
        ├── ThemePalette.java
        ├── RoundedPanel.java
        ├── RoundedButton.java
        ├── SidebarIcon.java
        ├── ChartPanel.java
        ├── DashboardFrame.java
        ├── DashboardPanel.java
        ├── AddTransactionPanel.java
        ├── TransactionPanel.java
        ├── BudgetPanel.java
        ├── ReportPanel.java
        ├── CategoryPanel.java
        ├── SettingsPanel.java
        └── AboutPanel.java
data/
├── transactions.json
├── budgets.json
├── categories.json
└── settings.json
screenshots/
├── dashboard.png
├── transactions.png
├── budgets.png
└── reports.png
```

## Features

- **Dashboard:** Real-time KPI cards (Total Income, Total Expenses, Available Balance, Monthly Budget, Budget Spent, Remaining Budget), Java 2D Expense Category Donut Chart, Monthly Income vs Expense Bar Chart, Recent Transactions, Budget Progress Indicators, and Quick Actions.
- **Add Transaction:** Validated form for Date, Type (`Income`/`Expense`), Category, Amount (`> 0`), and Description with immediate JSON persistence.
- **Transaction Management:** Search, multi-criteria filtering (Type, Category, Date Range), sorting (Date & Amount), Edit dialog, and Delete with confirmation.
- **Manage Budgets:** Monthly category budgets with progress bars, remaining amount, 80%+ warning alerts, and >100% exceeded-budget alerts.
- **Reports & Analytics:** Daily, Weekly, Monthly expense summaries, Category-wise expense breakdown, Income vs Expense comparison, and Budget Utilization report.
- **Categories:** View, add, edit, and safe-delete categories (prevents deleting categories in active use).
- **Settings:** Currency selection (INR ₹ default, USD $, EUR €, GBP £, JPY ¥), theme selection (`Light` / `Soft Slate`), and data folder inspection.

## Setup & Execution

### 1. Compile

```powershell
mkdir out -Force
$files = Get-ChildItem -Path src -Recurse -Filter "*.java" | ForEach-Object { $_.FullName }
javac -encoding UTF-8 -d out $files
```

### 2. Run

```powershell
java -cp out com.expensemanager.Main
```

### 3. Run Verification Suite (Optional)

```powershell
javac -encoding UTF-8 -cp out -d out test\VerificationSuite.java
java -cp out VerificationSuite
```
