export interface UserProfile {
  id: string;
  email: string;
  fullName: string;
}

export interface AuthResponse {
  accessToken: string;
  user: UserProfile;
}

export interface AppSettings {
  currencyCode: string;
  currencySymbol: string;
  theme: string;
  dateFormat: string;
  userName: string;
}

export interface CategoryItem {
  id: string;
  name: string;
  type: 'EXPENSE' | 'INCOME' | 'BOTH';
  colorHex: string;
  defaultCategory: boolean;
  transactionCount: number;
  budgetCount: number;
}

export interface TransactionItem {
  id: string;
  date: string;
  type: 'INCOME' | 'EXPENSE';
  typeLabel: string;
  category: string;
  categoryId: string;
  paymentMethod: string;
  amount: number;
  description: string;
}

export interface TransactionListResponse {
  items: TransactionItem[];
  count: number;
  filteredIncome: number;
  filteredExpenses: number;
}

export interface BudgetItem {
  id: string;
  category: string;
  categoryId: string;
  month: string;
  limitAmount: number;
  spent: number;
  remaining: number;
  percentage: number;
  status: string;
}

export interface BudgetListResponse {
  month: string;
  totalBudget: number;
  totalSpent: number;
  remainingBudget: number;
  items: BudgetItem[];
}

export interface SavingsGoalItem {
  id: string;
  name: string;
  targetAmount: number;
  currentAmount: number;
  remainingAmount: number;
  percentage: number;
  targetDate: string | null;
}

export interface RecurringItem {
  id: string;
  type: 'INCOME' | 'EXPENSE';
  typeLabel: string;
  category: string;
  paymentMethod: string;
  amount: number;
  description: string;
  frequency: 'DAILY' | 'WEEKLY' | 'MONTHLY';
  frequencyLabel: string;
  startDate: string;
  endDate: string | null;
  lastGeneratedDate: string | null;
  active: boolean;
}

export interface BillReminderItem {
  id: string;
  title: string;
  category: string;
  amount: number;
  dueDate: string;
  reminderDate: string;
  paid: boolean;
  overdue: boolean;
  paidDate: string | null;
}

export interface DashboardResponse {
  currentMonth: string;
  totalIncome: number;
  totalExpenses: number;
  availableBalance: number;
  monthlyBudget: number;
  budgetSpent: number;
  remainingBudget: number;
  budgetUsedPercentage: number;
  savingsRate: number;
  topCategory: string;
  healthScore: {
    score: number;
    rating: string;
    factors: string[];
  };
  insights: string[];
  categoryExpenses: { category: string; amount: number; colorHex: string }[];
  monthlySeries: { month: string; income: number; expense: number }[];
  recentTransactions: TransactionItem[];
  budgetProgress: BudgetItem[];
  upcomingBills: { id: string; title: string; amount: number; dueDate: string; overdue: boolean }[];
  savingsGoals: SavingsGoalItem[];
  settings: AppSettings;
}

export interface ReportSummaryResponse {
  daily: { date: string; amount: number }[];
  weekly: { week: string; amount: number }[];
  monthly: { month: string; amount: number }[];
  categoryReport: { category: string; amount: number; percentage: number; colorHex: string }[];
  budgetUtilization: BudgetItem[];
  incomeVsExpense: { month: string; income: number; expense: number }[];
  insights: string[];
  healthScore: { score: number; rating: string; factors: string[] };
}

export interface CalendarResponse {
  month: string;
  firstDayOfWeek: number;
  days: {
    date: string;
    day: number;
    income: number;
    expense: number;
    transactions: TransactionItem[];
  }[];
}
