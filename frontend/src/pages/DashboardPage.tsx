import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  ArcElement, BarElement, CategoryScale, Chart as ChartJS,
  Legend, LinearScale, Tooltip
} from 'chart.js';
import { Bar, Doughnut } from 'react-chartjs-2';
import { fetchWithCache, getCachedData } from '../api/dataCache';
import { DashboardSkeleton } from '../components/Skeletons';
import { useAuth } from '../context/AuthContext';
import type { DashboardResponse } from '../types';

ChartJS.register(ArcElement, Tooltip, Legend, CategoryScale, LinearScale, BarElement);

export function statusBadgeClass(status: string) {
  if (status === 'Exceeded') return 'badge badge-red';
  if (status === 'Near limit') return 'badge badge-orange';
  if (status === 'Approaching limit') return 'badge badge-amber';
  return 'badge badge-green';
}

export function healthBadgeClass(rating: string) {
  if (rating === 'No Data') return 'badge badge-slate';
  if (rating === 'Needs Attention') return 'badge badge-red';
  if (rating === 'Fair') return 'badge badge-amber';
  return 'badge badge-green';
}

function buildHealthSuggestions(data: DashboardResponse): string[] {
  if (data.healthScore.rating === 'No Data') {
    return ['Record your first income or expense transaction and set a monthly budget to unlock your Financial Health Score.'];
  }
  const suggestions: string[] = [];
  if (data.totalIncome <= 0) {
    suggestions.push('Add your income entries to compute an accurate savings rate.');
  } else if (data.savingsRate < 20) {
    suggestions.push(`Your current savings rate is ${data.savingsRate}%. Increasing it to 20%+ can raise your Savings Rate score.`);
  }
  const exceeded = data.budgetProgress.filter(b => b.percentage > 100);
  if (exceeded.length > 0) {
    suggestions.push(`Reduce spending or adjust limits in ${exceeded.map(b => b.category).join(', ')} to recover Budget Adherence points.`);
  } else if (data.budgetProgress.length === 0) {
    suggestions.push('Set monthly category budgets to earn full Budget Adherence points.');
  }
  if (data.upcomingBills.some(b => b.overdue)) {
    suggestions.push('Mark or pay overdue bills in Bill Reminders to restore full Bill Punctuality points.');
  }
  if (data.savingsGoals.length === 0) {
    suggestions.push('Create a Savings Goal to track progress toward your financial targets.');
  }
  if (suggestions.length === 0) {
    suggestions.push('Great financial discipline! Keep maintaining your savings rate, budgets, and on-time bill payments.');
  }
  return suggestions;
}

export function DashboardPage() {
  const { formatMoney } = useAuth();
  const [data, setData] = useState<DashboardResponse | null>(() => getCachedData<DashboardResponse>('dashboard') ?? null);
  const [error, setError] = useState('');

  const loadDashboard = () => {
    setError('');
    fetchWithCache<DashboardResponse>('dashboard', '/api/dashboard')
      .then(setData)
      .catch(e => setError(e instanceof Error ? e.message : 'Failed to load dashboard.'));
  };

  useEffect(() => {
    loadDashboard();
  }, []);

  if (error && !data) {
    return (
      <div className="error-banner" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 12 }}>
        <span>{error}</span>
        <button className="btn btn-ghost" type="button" onClick={loadDashboard}>Retry</button>
      </div>
    );
  }
  if (!data) return <DashboardSkeleton />;

  const donutData = {
    labels: data.categoryExpenses.map(c => c.category),
    datasets: [{
      data: data.categoryExpenses.map(c => c.amount),
      backgroundColor: data.categoryExpenses.map(c => c.colorHex),
      borderWidth: 0,
    }],
  };

  const barData = {
    labels: data.monthlySeries.map(m => m.month),
    datasets: [
      { label: 'Income', data: data.monthlySeries.map(m => m.income), backgroundColor: '#10b981' },
      { label: 'Expense', data: data.monthlySeries.map(m => m.expense), backgroundColor: '#ef4444' },
    ],
  };

  const healthColor =
    data.healthScore.rating === 'No Data'
      ? '#64748b'
      : data.healthScore.score >= 70
      ? '#10b981'
      : data.healthScore.score >= 50
      ? '#f59e0b'
      : '#ef4444';
  const suggestions = buildHealthSuggestions(data);

  return (
    <>
      <div className="card" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 12 }}>
        <div>
          <h3 style={{ marginBottom: 2 }}>Quick Actions</h3>
          <p style={{ fontSize: 13, color: 'var(--text-muted)' }}>
            Record new income or expenses and review your financial health in real time.
          </p>
        </div>
        <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap' }}>
          <Link className="btn btn-primary" to="/add-transaction?type=INCOME" style={{ background: '#10b981', borderColor: '#10b981' }}>
            + Add Income
          </Link>
          <Link className="btn btn-primary" to="/add-transaction?type=EXPENSE">
            + Add Expense
          </Link>
          <Link className="btn btn-ghost" to="/reports">
            Reports &amp; Exports
          </Link>
        </div>
      </div>

      <div className="grid-4">
        <div className="card">
          <div style={{ fontSize: 12, color: 'var(--text-muted)' }}>TOTAL INCOME</div>
          <div style={{ fontSize: 24, fontWeight: 700, color: '#34d399', marginTop: 4 }}>{formatMoney(data.totalIncome)}</div>
        </div>
        <div className="card">
          <div style={{ fontSize: 12, color: 'var(--text-muted)' }}>TOTAL EXPENSES</div>
          <div style={{ fontSize: 24, fontWeight: 700, color: '#f87171', marginTop: 4 }}>{formatMoney(data.totalExpenses)}</div>
        </div>
        <div className="card">
          <div style={{ fontSize: 12, color: 'var(--text-muted)' }}>AVAILABLE BALANCE</div>
          <div style={{ fontSize: 24, fontWeight: 700, marginTop: 4 }}>{formatMoney(data.availableBalance)}</div>
        </div>
        <div className="card">
          <div style={{ fontSize: 12, color: 'var(--text-muted)' }}>MONTHLY BUDGET ({data.currentMonth})</div>
          <div style={{ fontSize: 24, fontWeight: 700, marginTop: 4 }}>{formatMoney(data.monthlyBudget)}</div>
          <div style={{ fontSize: 12, color: 'var(--text-muted)', marginTop: 4 }}>
            Spent: {formatMoney(data.budgetSpent)} ({data.budgetUsedPercentage}%)
          </div>
        </div>
      </div>

      <div className="grid-2">
        <div className="card">
          <h3 style={{ marginBottom: 14 }}>Expense Breakdown by Category</h3>
          {data.categoryExpenses.length === 0 ? (
            <p style={{ color: 'var(--text-muted)' }}>No expense transactions recorded yet.</p>
          ) : (
            <div style={{ maxHeight: 280, display: 'flex', justifyContent: 'center' }}>
              <Doughnut data={donutData} options={{ maintainAspectRatio: false }} />
            </div>
          )}
        </div>

        <div className="card">
          <h3 style={{ marginBottom: 14 }}>Monthly Income vs Expense</h3>
          {data.monthlySeries.length === 0 ? (
            <p style={{ color: 'var(--text-muted)' }}>No monthly records yet.</p>
          ) : (
            <div style={{ maxHeight: 280 }}>
              <Bar data={barData} options={{ maintainAspectRatio: false }} />
            </div>
          )}
        </div>
      </div>

      <div className="grid-2">
        <div className="card">
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 10 }}>
            <h3>Financial Health Score</h3>
            <span className={healthBadgeClass(data.healthScore.rating)}>
              {data.healthScore.score} / 100 — {data.healthScore.rating}
            </span>
          </div>
          <div className="progress-track" style={{ marginBottom: 12 }}>
            <div
              className="progress-fill"
              style={{
                width: `${Math.min(100, Math.max(0, data.healthScore.score))}%`,
                background: healthColor,
              }}
            />
          </div>
          <ul style={{ paddingLeft: 18, display: 'flex', flexDirection: 'column', gap: 6, fontSize: 14 }}>
            {data.healthScore.factors.map((f, i) => <li key={i}>{f}</li>)}
          </ul>
          <h4 style={{ marginTop: 14, marginBottom: 6 }}>Suggestions</h4>
          <ul style={{ paddingLeft: 18, display: 'flex', flexDirection: 'column', gap: 5, fontSize: 13, color: 'var(--text-muted)' }}>
            {suggestions.map((s, i) => <li key={i}>{s}</li>)}
          </ul>
          <h4 style={{ marginTop: 14, marginBottom: 6 }}>Insights</h4>
          <ul style={{ paddingLeft: 18, display: 'flex', flexDirection: 'column', gap: 6, fontSize: 13, color: 'var(--text-muted)' }}>
            {data.insights.map((ins, i) => <li key={i}>{ins}</li>)}
          </ul>
        </div>

        <div className="card">
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12 }}>
            <h3>Budget Progress ({data.currentMonth})</h3>
            <Link to="/budgets" style={{ fontSize: 13 }}>Manage</Link>
          </div>
          {data.budgetProgress.length === 0 ? (
            <p style={{ color: 'var(--text-muted)' }}>No budgets set for this month.</p>
          ) : (
            <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
              {data.budgetProgress.map(b => (
                <div key={b.id}>
                  <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 14, marginBottom: 4 }}>
                    <span><strong>{b.category}</strong> ({formatMoney(b.spent)} / {formatMoney(b.limitAmount)})</span>
                    <span className={statusBadgeClass(b.status)}>{b.status} ({b.percentage}%)</span>
                  </div>
                  <div className="progress-track">
                    <div
                      className="progress-fill"
                      style={{
                        width: `${Math.min(100, b.percentage)}%`,
                        background: b.percentage > 100 ? '#ef4444' : b.percentage >= 75 ? '#f59e0b' : '#10b981',
                      }}
                    />
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>

      <div className="grid-2">
        <div className="card">
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12 }}>
            <h3>Recent Transactions</h3>
            <Link to="/transactions" style={{ fontSize: 13 }}>View all</Link>
          </div>
          {data.recentTransactions.length === 0 ? (
            <p style={{ color: 'var(--text-muted)' }}>No transactions recorded yet.</p>
          ) : (
            <div className="table-wrap">
              <table>
                <thead><tr><th>Date</th><th>Category</th><th>Description</th><th>Amount</th></tr></thead>
                <tbody>
                  {data.recentTransactions.map(t => (
                    <tr key={t.id}>
                      <td>{t.date}</td>
                      <td>{t.category}</td>
                      <td>{t.description}</td>
                      <td style={{ color: t.type === 'INCOME' ? '#34d399' : '#f87171', fontWeight: 600 }}>
                        {t.type === 'INCOME' ? '+' : '-'}{formatMoney(t.amount)}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>

        <div className="card">
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12 }}>
            <h3>Upcoming Bills (7 Days)</h3>
            <Link to="/bills" style={{ fontSize: 13 }}>Manage</Link>
          </div>
          {data.upcomingBills.length === 0 ? (
            <p style={{ color: 'var(--text-muted)' }}>No upcoming unpaid bills.</p>
          ) : (
            <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
              {data.upcomingBills.map(b => (
                <div key={b.id} style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                  <div>
                    <div style={{ fontWeight: 600 }}>{b.title}</div>
                    <div style={{ fontSize: 12, color: 'var(--text-muted)' }}>Due {b.dueDate}</div>
                  </div>
                  <div style={{ display: 'flex', gap: 8, alignItems: 'center' }}>
                    <span>{formatMoney(b.amount)}</span>
                    {b.overdue && <span className="badge badge-red">Overdue</span>}
                  </div>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>

      <div className="card">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 12 }}>
          <h3>Savings Goals</h3>
          <Link to="/goals" style={{ fontSize: 13 }}>Manage Goals</Link>
        </div>
        {data.savingsGoals.length === 0 ? (
          <p style={{ color: 'var(--text-muted)' }}>No savings goals created yet.</p>
        ) : (
          <div className="grid-2">
            {data.savingsGoals.slice(0, 4).map(g => (
              <div key={g.id} style={{ border: '1px solid var(--border)', borderRadius: 10, padding: 12 }}>
                <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 14, marginBottom: 6 }}>
                  <strong>{g.name}</strong>
                  <span className="badge badge-green">{g.percentage}%</span>
                </div>
                <div style={{ fontSize: 13, color: 'var(--text-muted)', marginBottom: 6 }}>
                  {formatMoney(g.currentAmount)} / {formatMoney(g.targetAmount)}
                </div>
                <div className="progress-track">
                  <div className="progress-fill" style={{ width: `${Math.min(100, g.percentage)}%`, background: '#10b981' }} />
                </div>
              </div>
            ))}
          </div>
        )}
      </div>
    </>
  );
}
