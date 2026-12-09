# Project Report: Personal Expense and Budget Manager

---

## 1. Abstract

The **Personal Expense and Budget Manager** is a full-stack desktop financial management application designed to help individuals record income and expenses, enforce monthly category budgets, track savings goals, automate recurring transactions, manage bill reminders, and analyze spending patterns. Built on **Java JDK 21** using **Object-Oriented Programming (OOP)** principles, the backend exposes a **Spring Boot 3.3.6** REST API with **Jackson** JSON serialization and **BigDecimal** financial precision, persisting all user data locally in structured **JSON files** without requiring an external database server. The desktop frontend is packaged with **Electron** and styled in an **Emerald & Champagne** theme using **HTML5**, **CSS3**, **JavaScript**, **Three.js** for subtle 3D depth, **GSAP** for smooth UI transitions and animated counters, **Chart.js** for interactive financial visualizations, and **Lucide** icons.

---

## 2. Introduction

Managing personal finances effectively requires visibility into daily cashflow, adherence to monthly category limits, timely bill payments, and progress toward long-term savings goals. Many users rely on manual notebooks or basic spreadsheets that lack automated calculations, real-time budget warnings, and visual analytics, while cloud-based finance apps often require internet connectivity, subscriptions, or sharing sensitive financial data with third-party servers.

The **Personal Expense and Budget Manager** solves this by providing a self-contained, offline-first desktop application. It combines a robust **Java 21 Spring Boot** backend—reusing modular Core Java domain models, managers, and atomic JSON file storage—with a modern **Electron** desktop interface featuring real-time analytics, rule-based financial insights, and CSV/PDF report exports.

---

## 3. Problem Statement

Individuals often struggle with personal financial tracking due to the following challenges:
- **Fragmented Tracking:** Recording daily expenses, income, bills, and savings goals across separate notes or spreadsheets leads to inconsistent records and calculation errors.
- **Lack of Proactive Budget Alerts:** Without real-time utilization tracking, users frequently overspend in categories like Food, Shopping, or Bills before realizing their monthly limit has been exceeded.
- **Manual Effort for Recurring Entries:** Fixed monthly/weekly income and bills (such as salaries, rent, or internet subscriptions) must be re-entered manually, causing omissions or duplicate entries.
- **Privacy & Dependency Concerns:** Database-backed or cloud-hosted tools require complex setup (MySQL/PostgreSQL) or external servers, whereas local desktop users need zero-configuration, permanent offline storage.

---

## 4. Objectives

- Build a **complete, functional desktop application** for managing personal income, expenses, budgets, savings goals, recurring transactions, and bill reminders.
- Apply **Core Java and Object-Oriented Programming (OOP)** concepts cleanly across models, managers, storage, and REST controllers.
- Perform **accurate financial calculations** using `BigDecimal` precision derived strictly from stored user records (displaying `₹ 0.00` on a fresh launch with no dummy data).
- Ensure **permanent, crash-safe local JSON persistence** across application restarts, including backup/restore and corrupted-file recovery.
- Deliver an **intuitive Emerald & Champagne 3D-enhanced UI** using Electron, HTML5, CSS3, Three.js, GSAP, Chart.js, and Lucide.
- Package the application for **Windows** with a bundled Java 21 runtime (`jlink` JRE) and Spring Boot backend.

---

## 5. Existing System

Before migrating to the Spring Boot + Electron architecture (and in traditional manual workflows), personal finance tracking had the following characteristics:
- **Manual / Spreadsheet Systems:** Prone to formula errors, lack automated category-level budget warnings, do not generate visual charts automatically, and offer no recurring-transaction automation or bill reminders.
- **Initial Swing Prototype (`backup_swing_v1/`):** The earlier version of this project ran as a monolithic Java Swing desktop application (`com.expensemanager.Main`) where UI panels directly invoked manager classes in-process. While functional, Swing lacked modern glassmorphism, web-standard CSS 3D depth, Three.js/GSAP motion, and decoupled REST APIs.

---

## 6. Proposed System

The proposed **Personal Expense and Budget Manager** upgrades the architecture into a **decoupled, two-tier local desktop application**:
- **Backend Tier (Java 21 + Spring Boot + Maven):** Exposes 11 RESTful API controllers (`/api/health`, `/api/dashboard`, `/api/transactions`, `/api/budgets`, `/api/goals`, `/api/recurring`, `/api/bills`, `/api/reports`, `/api/calendar`, `/api/categories`, `/api/settings`) backed by Core Java managers and `BigDecimal` calculations (`MoneyUtil`).
- **Storage Tier (Local JSON Files):** Persists all records in `data/` (`transactions.json`, `budgets.json`, `categories.json`, `settings.json`, `savings_goals.json`, `recurring_transactions.json`, `bill_reminders.json`) using atomic temporary-file writes (`JsonWriter`) and safe recovery (`JsonStorage`).
- **Presentation Tier (Electron + HTML5/CSS3/JS):** Launches and monitors the Spring Boot backend, waits for `/api/health` readiness, and renders 13 navigation modules with Three.js 3D background graphics, GSAP animations, Chart.js charts, and Lucide icons.

---

## 7. Methodology

The project was developed and migrated using an incremental, verification-driven methodology:
1. **Inspection & Backup:** Audited the existing codebase and created a full backup (`backup_swing_v1/`) while preserving all `data/*.json` files.
2. **Maven & Spring Boot Setup:** Configured `pom.xml` for Java 21 and Spring Boot `3.3.6`, wiring existing Core Java managers as Spring beans in `AppServiceConfig`.
3. **REST API Layer & `BigDecimal` Precision:** Built REST controllers for every module with global exception handling (`ApiExceptionHandler`) and `MoneyUtil` (`BigDecimal` with `RoundingMode.HALF_UP`).
4. **Design System & 3D Motion:** Implemented CSS custom properties (`tokens.css`) for the Emerald & Champagne palette, glassmorphic cards (`app.css`), Three.js background (`motion3d.js`), GSAP counters/transitions, and Chart.js visualizations (`charts.js`).
5. **Module-by-Module Frontend Integration:** Connected all modules (Dashboard, Add Income, Add Expense, Transactions, Manage Budgets, Savings Goals, Recurring Transactions, Bill Reminders, Reports & CSV/PDF Export, Calendar, Categories, Settings, About) to the live REST API.
6. **Desktop Packaging & Testing:** Generated a custom Java 21 JRE via `jlink`, packaged the Windows app with `electron-builder`, and verified with JUnit 5 `MockMvc` tests (`BackendApiTests`) and live Electron + Spring Boot startup checks.

---

## 8. Core Java and OOP Concepts Used

- **Abstraction & Inheritance:** `FinancialRecord` (`src/main/java/com/expensemanager/model/FinancialRecord.java`) is an abstract base class holding `id`, `amount`, and `createdAt`, with abstract methods `getRecordType()` and `getSummary()`. Concrete classes `Transaction`, `Budget`, `SavingsGoal`, `RecurringTransaction`, and `BillReminder` inherit from `FinancialRecord`.
- **Polymorphism:** Subclasses override `getRecordType()` and `getSummary()` to provide record-specific behavior.
- **Encapsulation:** Model fields are `private` with validated getters and setters (e.g., `setAmount()` rejects negative amounts).
- **Interfaces:** `DataStorage<T>` defines the persistence contract (`load()`, `save()`, `getFilePath()`) implemented by `JsonStorage<T>`; `DataChangeListener` defines the observer callback `onDataChanged()`.
- **Constructor & Method Overloading:** `Transaction` and `Budget` provide overloaded constructors (e.g., with/without `id`, `paymentMethod`, `createdAt`); `Transaction.getSummary()` and `BudgetManager.getSpentAmount()` provide overloaded signatures.
- **Exception Handling:** Custom `JsonParseException`, `IllegalArgumentException` validation in managers, and centralized `@RestControllerAdvice` (`ApiExceptionHandler`) returning HTTP `400`/`500` JSON responses.
- **Collections & Streams:** Extensive use of `List`, `ArrayList`, `Map`, `LinkedHashMap`, `TreeMap`, `Comparator`, and Java Streams for filtering, sorting, and aggregations.
- **File I/O & Atomic Persistence:** `java.nio.file.Files` with temporary file creation and `ATOMIC_MOVE` / `REPLACE_EXISTING` in `JsonWriter`, plus `BackupManager` and `ReportExporter` (CSV and PDF 1.4 generation).

---

## 9. System Workflow

1. **Application Launch:** The user runs `run.bat` or `Personal Expense and Budget Manager.exe`.
2. **Backend Startup (`electron/main.js`):** Electron displays `loading.html` and spawns the Spring Boot JAR (`expense-manager-backend.jar`) using the Java 21 runtime, passing `-Dexpense.data.dir` and `-DSERVER_PORT=18080`.
3. **Initialization & Recurring Check (`AppServiceConfig`):** Spring Boot initializes all managers, loads existing JSON files from `data/`, and runs `RecurringTransactionManager.processDueTransactions()` (checking `lastGeneratedDate` and existing records to prevent duplicates).
4. **Readiness Handshake:** Electron polls `GET http://127.0.0.1:18080/api/health`. Once `200 OK` (`status: UP`) is received, Electron loads `index.html`.
5. **User Interaction & Persistence:** When the user adds/edits/deletes a transaction, budget, goal, bill, or setting, `api.js` sends a REST request (`POST`/`PUT`/`PATCH`/`DELETE`). The Spring controller validates input, updates the manager, atomically writes to `data/*.json`, and returns updated `BigDecimal` totals so the UI, KPI counters, and Chart.js charts refresh immediately.
6. **Graceful Shutdown:** Closing the Electron window triggers `before-quit`, which cleanly terminates the Spring Boot child process.

---

## 10. Technology Stack

| Layer | Technologies Used |
| :--- | :--- |
| **Language & Runtime** | Java JDK 21 (Eclipse Temurin 21.0.13) + `jlink` custom JRE |
| **Backend Framework** | Spring Boot 3.3.6 (`spring-boot-starter-web`, `spring-boot-starter-test`) |
| **Build Tool** | Apache Maven 3.9.9 (`pom.xml`) |
| **JSON Processing** | Jackson (`jackson-datatype-jsr310`) + Core Java `JsonReader` / `JsonWriter` |
| **Desktop Wrapper** | Electron 33.x & `electron-builder` 25.x (Windows packaging) |
| **Frontend Structure & Style** | HTML5, CSS3 (Custom Properties, Glassmorphism, 3D Transforms), JavaScript (ES Modules) |
| **3D, Motion & Charts** | Three.js (`0.170.0`), GSAP (`3.12.5`), Chart.js (`4.4.7`), Lucide Icons (`0.468.0`) |
| **Data Storage** | Local JSON files (`data/*.json`) |
| **Testing** | JUnit 5, Spring Boot `MockMvc`, and live Electron + HTTP integration verification |

---

## 11. Software Requirements

### Development Environment
- **Operating System:** Windows 10 / Windows 11 (64-bit)
- **Java Development Kit:** Java JDK 21
- **Build Tool:** Apache Maven 3.9+
- **Node.js & npm:** Node.js 20+ (tested on Node `v24.16.0`, npm `11.13.0`)
- **IDE:** Google Antigravity

### End-User / Runtime Environment (Packaged Build)
- **Operating System:** Windows 10 / Windows 11 (64-bit)
- **Java Runtime:** Bundled inside `dist-electron/win-unpacked/resources/jre21/` (no separate Java installation required)
- **Disk Space:** ~350 MB for packaged Electron + JRE + backend JAR
- **RAM:** Minimum 4 GB RAM recommended

---

## 12. Limitations

- **Single-User Local Storage:** Data is stored in local JSON files on a single machine; there is no multi-user authentication or real-time cloud sync across devices.
- **No Direct Bank API Integration:** Transactions, bills, and balances are entered manually or via recurring schedules rather than fetched automatically from bank accounts.
- **Large Dataset Scaling:** JSON file parsing loads all records into memory at startup, which is fast for personal use (thousands of records) but less suited for enterprise-scale datasets (millions of rows).
- **Single-Page PDF Export:** The pure Core Java `ReportExporter` generates a single-page PDF 1.4 summary (up to 48 lines) without external PDF libraries.
- **Rule-Based Insights Only:** Financial insights and health scores use deterministic rules rather than machine learning models.

---

## 13. Future Enhancements

- **Multi-Page PDF & Excel Exports:** Extend the PDF generator to support multi-page reports and embedded chart snapshots.
- **Encrypted Local Backups:** Add optional password-based AES encryption for exported JSON backup archives.
- **CSV / Bank Statement Import:** Allow importing transactions directly from bank CSV statements with automatic category mapping.
- **Multi-Currency Conversion:** Support live or user-defined exchange rates for users tracking accounts in multiple currencies.
- **Optional Cloud Sync:** Add optional encrypted sync to user-owned cloud storage (e.g., Google Drive or OneDrive) while preserving offline-first operation.
