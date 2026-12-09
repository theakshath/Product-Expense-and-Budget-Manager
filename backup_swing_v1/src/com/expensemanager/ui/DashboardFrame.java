package com.expensemanager.ui;

import com.expensemanager.manager.BillReminderManager;
import com.expensemanager.manager.BudgetManager;
import com.expensemanager.manager.CategoryManager;
import com.expensemanager.manager.DataChangeListener;
import com.expensemanager.manager.FinancialInsightsEngine;
import com.expensemanager.manager.RecurringTransactionManager;
import com.expensemanager.manager.SavingsGoalManager;
import com.expensemanager.manager.SettingsManager;
import com.expensemanager.manager.TransactionManager;
import com.expensemanager.model.Transaction.TransactionType;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Main application window with Deep Navy (#0B1120) sidebar and all 13 navigation items.
 */
public class DashboardFrame extends JFrame implements DataChangeListener {
    private static final long serialVersionUID = 1L;
    private final TransactionManager transactionManager;
    private final BudgetManager budgetManager;
    private final CategoryManager categoryManager;
    private final SettingsManager settingsManager;
    private final SavingsGoalManager savingsGoalManager;
    private final RecurringTransactionManager recurringManager;
    private final BillReminderManager billReminderManager;
    private final FinancialInsightsEngine insightsEngine;

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel contentPanel = new JPanel(cardLayout);
    private final Map<String, JButton> navButtons = new LinkedHashMap<>();
    private JPanel headerBar;
    private JLabel headerTitleLabel;
    private JLabel headerSubtitleLabel;
    private RoundedPanel datePill;
    private JLabel dateLabel;
    private String activePage = "Dashboard";

    private DashboardPanel dashboardPanel;
    private AddTransactionPanel addTransactionPanel;
    private TransactionPanel transactionPanel;
    private BudgetPanel budgetPanel;
    private SavingsGoalPanel savingsGoalPanel;
    private RecurringTransactionPanel recurringPanel;
    private BillReminderPanel billReminderPanel;
    private ReportPanel reportPanel;
    private CalendarPanel calendarPanel;
    private CategoryPanel categoryPanel;
    private SettingsPanel settingsPanel;
    private AboutPanel aboutPanel;

    private static final Map<String, String> PAGE_SUBTITLES = Map.ofEntries(
            Map.entry("Dashboard", "Real-time overview of your cashflow, budgets & financial health"),
            Map.entry("Add Transaction", "Record a new income or expense entry to your ledger"),
            Map.entry("Transactions", "Search, filter, sort, edit and audit your records"),
            Map.entry("Manage Budgets", "Set monthly category limits and monitor budget health"),
            Map.entry("Savings Goals", "Track target savings and add goal contributions"),
            Map.entry("Recurring Transactions", "Automate daily, weekly and monthly income/expenses"),
            Map.entry("Bill Reminders", "Manage upcoming bills, due dates and payments"),
            Map.entry("Reports & Analytics", "Visual breakdown, insights, PDF & CSV exports"),
            Map.entry("Calendar", "Monthly financial calendar with daily transaction totals"),
            Map.entry("Categories", "Customize expense & income categories and colors"),
            Map.entry("Settings", "Configure theme, currency, date format, backup & restore"),
            Map.entry("About", "Architecture, OOP design and application information")
    );

    public DashboardFrame(TransactionManager transactionManager,
                          BudgetManager budgetManager,
                          CategoryManager categoryManager,
                          SettingsManager settingsManager,
                          SavingsGoalManager savingsGoalManager,
                          RecurringTransactionManager recurringManager,
                          BillReminderManager billReminderManager,
                          FinancialInsightsEngine insightsEngine) {
        super("Personal Expense and Budget Manager");
        this.transactionManager = transactionManager;
        this.budgetManager = budgetManager;
        this.categoryManager = categoryManager;
        this.settingsManager = settingsManager;
        this.savingsGoalManager = savingsGoalManager;
        this.recurringManager = recurringManager;
        this.billReminderManager = billReminderManager;
        this.insightsEngine = insightsEngine;

        ThemePalette.setTheme(settingsManager.getSettings().getTheme());

        this.transactionManager.addListener(this);
        this.budgetManager.addListener(this);
        this.categoryManager.addListener(this);
        this.settingsManager.addListener(this);
        this.savingsGoalManager.addListener(this);
        this.recurringManager.addListener(this);
        this.billReminderManager.addListener(this);

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1140, 740));
        setSize(1360, 860);
        setLocationRelativeTo(null);

        buildLayout();
        navigateTo("Dashboard");
    }

    private void buildLayout() {
        setLayout(new BorderLayout());

        // Deep Navy Sidebar (#0B1120)
        JPanel sidebar = new JPanel();
        sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
        sidebar.setBackground(ThemePalette.SIDEBAR_BG);
        sidebar.setPreferredSize(new Dimension(245, 0));
        sidebar.setBorder(BorderFactory.createEmptyBorder(18, 12, 16, 12));

        // Brand Card
        JPanel brandPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        brandPanel.setOpaque(false);
        brandPanel.setAlignmentX(LEFT_ALIGNMENT);
        brandPanel.setMaximumSize(new Dimension(225, 48));

        JPanel logoBadge = new JPanel() {
            private static final long serialVersionUID = 1L;
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(ThemePalette.PRIMARY);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
                g2.setColor(Color.WHITE);
                g2.setFont(new Font("Segoe UI", Font.BOLD, 17));
                g2.drawString("\u20B9", 12, 24);
                g2.dispose();
            }
        };
        logoBadge.setOpaque(false);
        logoBadge.setPreferredSize(new Dimension(36, 36));

        JPanel brandText = new JPanel();
        brandText.setLayout(new BoxLayout(brandText, BoxLayout.Y_AXIS));
        brandText.setOpaque(false);
        JLabel appBrand = new JLabel("ExpenseManager");
        appBrand.setFont(new Font("Segoe UI", Font.BOLD, 17));
        appBrand.setForeground(Color.WHITE);
        JLabel appSub = new JLabel("Plan \u2022 Track \u2022 Save");
        appSub.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        appSub.setForeground(ThemePalette.SIDEBAR_MUTED);
        brandText.add(appBrand);
        brandText.add(appSub);

        brandPanel.add(logoBadge);
        brandPanel.add(brandText);
        sidebar.add(brandPanel);
        sidebar.add(Box.createVerticalStrut(14));

        addNavButton(sidebar, "Dashboard", SidebarIcon.Kind.DASHBOARD);
        addNavButton(sidebar, "Add Transaction", SidebarIcon.Kind.ADD);
        addNavButton(sidebar, "Transactions", SidebarIcon.Kind.TRANSACTIONS);
        addNavButton(sidebar, "Manage Budgets", SidebarIcon.Kind.BUDGETS);
        addNavButton(sidebar, "Savings Goals", SidebarIcon.Kind.GOALS);
        addNavButton(sidebar, "Recurring Transactions", SidebarIcon.Kind.RECURRING);
        addNavButton(sidebar, "Bill Reminders", SidebarIcon.Kind.BILLS);
        addNavButton(sidebar, "Reports & Analytics", SidebarIcon.Kind.REPORTS);
        addNavButton(sidebar, "Calendar", SidebarIcon.Kind.CALENDAR);
        addNavButton(sidebar, "Categories", SidebarIcon.Kind.CATEGORIES);
        addNavButton(sidebar, "Settings", SidebarIcon.Kind.SETTINGS);

        sidebar.add(Box.createVerticalGlue());

        JButton exitBtn = createSidebarButton("Logout / Exit", SidebarIcon.Kind.EXIT);
        exitBtn.addActionListener(e -> confirmExit());
        sidebar.add(exitBtn);

        add(sidebar, BorderLayout.WEST);

        // Right Area: Header + Content
        JPanel rightArea = new JPanel(new BorderLayout());
        headerBar = new JPanel(new BorderLayout());
        headerBar.setBackground(ThemePalette.cardBg());
        headerBar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, ThemePalette.borderColor()),
                BorderFactory.createEmptyBorder(12, 24, 12, 24)
        ));

        JPanel titleStack = new JPanel();
        titleStack.setLayout(new BoxLayout(titleStack, BoxLayout.Y_AXIS));
        titleStack.setOpaque(false);
        headerTitleLabel = new JLabel("Dashboard");
        headerTitleLabel.setFont(ThemePalette.FONT_TITLE);
        headerTitleLabel.setForeground(ThemePalette.textPrimary());
        headerSubtitleLabel = new JLabel(PAGE_SUBTITLES.get("Dashboard"));
        headerSubtitleLabel.setFont(ThemePalette.FONT_SMALL);
        headerSubtitleLabel.setForeground(ThemePalette.textSecondary());
        titleStack.add(headerTitleLabel);
        titleStack.add(headerSubtitleLabel);

        datePill = new RoundedPanel(new FlowLayout(FlowLayout.CENTER, 12, 6), 14);
        datePill.setBackground(ThemePalette.subtleSurfaceBg());
        datePill.setDrawShadow(false);
        dateLabel = new JLabel("Today: " + settingsManager.formatDate(LocalDate.now()));
        dateLabel.setFont(ThemePalette.FONT_SMALL);
        dateLabel.setForeground(ThemePalette.textPrimary());
        datePill.add(dateLabel);

        headerBar.add(titleStack, BorderLayout.WEST);
        headerBar.add(datePill, BorderLayout.EAST);
        rightArea.add(headerBar, BorderLayout.NORTH);

        // Initialize all modules
        dashboardPanel = new DashboardPanel(transactionManager, budgetManager, categoryManager,
                settingsManager, savingsGoalManager, billReminderManager, insightsEngine,
                this::navigateTo, this::openQuickAdd);
        addTransactionPanel = new AddTransactionPanel(transactionManager, categoryManager, settingsManager);
        transactionPanel = new TransactionPanel(transactionManager, categoryManager,
                settingsManager, () -> navigateTo("Add Transaction"));
        budgetPanel = new BudgetPanel(budgetManager, categoryManager, settingsManager);
        savingsGoalPanel = new SavingsGoalPanel(savingsGoalManager, settingsManager);
        recurringPanel = new RecurringTransactionPanel(recurringManager, transactionManager, categoryManager, settingsManager);
        billReminderPanel = new BillReminderPanel(billReminderManager, categoryManager, settingsManager);
        reportPanel = new ReportPanel(transactionManager, budgetManager, categoryManager, settingsManager, insightsEngine);
        calendarPanel = new CalendarPanel(transactionManager, settingsManager);
        categoryPanel = new CategoryPanel(categoryManager, transactionManager, budgetManager);
        settingsPanel = new SettingsPanel(settingsManager, this::reloadAllManagers);
        aboutPanel = new AboutPanel();

        contentPanel.add(dashboardPanel, "Dashboard");
        contentPanel.add(addTransactionPanel, "Add Transaction");
        contentPanel.add(transactionPanel, "Transactions");
        contentPanel.add(budgetPanel, "Manage Budgets");
        contentPanel.add(savingsGoalPanel, "Savings Goals");
        contentPanel.add(recurringPanel, "Recurring Transactions");
        contentPanel.add(billReminderPanel, "Bill Reminders");
        contentPanel.add(reportPanel, "Reports & Analytics");
        contentPanel.add(calendarPanel, "Calendar");
        contentPanel.add(categoryPanel, "Categories");
        contentPanel.add(settingsPanel, "Settings");
        contentPanel.add(aboutPanel, "About");

        rightArea.add(contentPanel, BorderLayout.CENTER);
        add(rightArea, BorderLayout.CENTER);
    }

    private void addNavButton(JPanel sidebar, String name, SidebarIcon.Kind iconKind) {
        JButton btn = createSidebarButton(name, iconKind);
        btn.addActionListener(e -> navigateTo(name));
        navButtons.put(name, btn);
        sidebar.add(btn);
        sidebar.add(Box.createVerticalStrut(2));
    }

    private JButton createSidebarButton(String text, SidebarIcon.Kind iconKind) {
        JButton btn = new JButton(text, new SidebarIcon(iconKind, ThemePalette.SIDEBAR_TEXT)) {
            private static final long serialVersionUID = 1L;
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getBackground());
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);

                if (text.equals(activePage)) {
                    g2.setColor(new Color(96, 165, 250));
                    g2.fillRoundRect(0, 6, 4, getHeight() - 12, 4, 4);
                }
                g2.dispose();
                super.paintComponent(g);
            }
        };
        btn.setFont(ThemePalette.FONT_BODY_BOLD);
        btn.setForeground(ThemePalette.SIDEBAR_TEXT);
        btn.setBackground(ThemePalette.SIDEBAR_BG);
        btn.setHorizontalAlignment(SwingConstants.LEFT);
        btn.setIconTextGap(11);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setContentAreaFilled(false);
        btn.setOpaque(false);
        btn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        btn.setPreferredSize(new Dimension(218, 36));
        btn.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        btn.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                if (!text.equals(activePage)) {
                    btn.setBackground(ThemePalette.SIDEBAR_HOVER);
                    btn.repaint();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (!text.equals(activePage)) {
                    btn.setBackground(ThemePalette.SIDEBAR_BG);
                    btn.repaint();
                }
            }
        });
        return btn;
    }

    public void navigateTo(String pageName) {
        activePage = pageName;
        headerTitleLabel.setText(pageName);
        headerSubtitleLabel.setText(PAGE_SUBTITLES.getOrDefault(pageName, ""));
        cardLayout.show(contentPanel, pageName);

        for (Map.Entry<String, JButton> entry : navButtons.entrySet()) {
            boolean isCurrent = entry.getKey().equals(pageName);
            entry.getValue().setBackground(isCurrent ? ThemePalette.SIDEBAR_ACTIVE : ThemePalette.SIDEBAR_BG);
            entry.getValue().setForeground(isCurrent ? Color.WHITE : ThemePalette.SIDEBAR_TEXT);
            entry.getValue().repaint();
        }
    }

    private void openQuickAdd(TransactionType type) {
        addTransactionPanel.presetType(type);
        navigateTo("Add Transaction");
    }

    private void reloadAllManagers() {
        settingsManager.load();
        ThemePalette.setTheme(settingsManager.getSettings().getTheme());
        categoryManager.load();
        transactionManager.load();
        budgetManager.load();
        savingsGoalManager.load();
        recurringManager.load();
        billReminderManager.load();
        onDataChanged();
    }

    private void confirmExit() {
        int res = JOptionPane.showConfirmDialog(this,
                "Are you sure you want to exit Personal Expense and Budget Manager?",
                "Confirm Exit", JOptionPane.YES_NO_OPTION);
        if (res == JOptionPane.YES_OPTION) {
            dispose();
            System.exit(0);
        }
    }

    @Override
    public void onDataChanged() {
        headerBar.setBackground(ThemePalette.cardBg());
        headerTitleLabel.setForeground(ThemePalette.textPrimary());
        headerSubtitleLabel.setForeground(ThemePalette.textSecondary());
        datePill.setBackground(ThemePalette.subtleSurfaceBg());
        dateLabel.setForeground(ThemePalette.textPrimary());
        dateLabel.setText("Today: " + settingsManager.formatDate(LocalDate.now()));

        dashboardPanel.refresh();
        addTransactionPanel.refreshCategories();
        transactionPanel.refresh();
        budgetPanel.refresh();
        savingsGoalPanel.refresh();
        recurringPanel.refresh();
        billReminderPanel.refresh();
        reportPanel.refresh();
        calendarPanel.refresh();
        categoryPanel.refresh();
        settingsPanel.refresh();
        aboutPanel.setBackground(ThemePalette.contentBg());
        repaint();
    }
}
