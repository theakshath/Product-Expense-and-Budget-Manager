import React, { useEffect, useState } from 'react';
import {
  ArcElement, BarElement, CategoryScale, Chart as ChartJS,
  Legend, LinearScale, Tooltip
} from 'chart.js';
import { Bar, Doughnut } from 'react-chartjs-2';
import { apiRequest, downloadFile } from '../api/client';
import { fetchWithCache, getCachedData, invalidateCachePrefixes } from '../api/dataCache';
import { PageSkeleton } from '../components/Skeletons';
import { useAuth } from '../context/AuthContext';
import { statusBadgeClass } from './DashboardPage';
import type { CalendarResponse, CategoryItem, ReportSummaryResponse } from '../types';

ChartJS.register(ArcElement, Tooltip, Legend, CategoryScale, LinearScale, BarElement);

export function ReportsPage() {
  const { formatMoney } = useAuth();
  const [data, setData] = useState<ReportSummaryResponse | null>(() => getCachedData<ReportSummaryResponse>('reports') ?? null);
  const [error, setError] = useState('');

  const loadReports = () => {
    setError('');
    fetchWithCache<ReportSummaryResponse>('reports', '/api/reports/summary')
      .then(setData)
      .catch(e => setError(e instanceof Error ? e.message : 'Failed to load reports.'));
  };

  useEffect(() => {
    loadReports();
  }, []);

  if (error && !data) {
    return (
      <div className="error-banner" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 12 }}>
        <span>{error}</span>
        <button className="btn btn-ghost" type="button" onClick={loadReports}>Retry</button>
      </div>
    );
  }
  if (!data) return <PageSkeleton />;

  return (
    <>
      <div className="card" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
        <div>
          <h3>Reports &amp; Exports</h3>
          <p style={{ fontSize: 13, color: 'var(--text-muted)' }}>
            Health Score: <strong>{data.healthScore.score}/100 ({data.healthScore.rating})</strong>
          </p>
        </div>
        <div style={{ display: 'flex', gap: 10 }}>
          <button className="btn btn-ghost" onClick={() => void downloadFile('/api/reports/export/csv', 'transactions_export.csv')}>
            Export CSV
          </button>
          <button className="btn btn-primary" onClick={() => void downloadFile('/api/reports/export/pdf', 'financial_report.pdf')}>
            Export PDF
          </button>
        </div>
      </div>

      <div className="grid-2">
        <div className="card">
          <h3 style={{ marginBottom: 12 }}>Category Breakdown</h3>
          {data.categoryReport.length === 0 ? <p style={{ color: 'var(--text-muted)' }}>No expenses yet.</p> : (
            <div style={{ maxHeight: 260, display: 'flex', justifyContent: 'center' }}>
              <Doughnut
                data={{
                  labels: data.categoryReport.map(c => c.category),
                  datasets: [{ data: data.categoryReport.map(c => c.amount), backgroundColor: data.categoryReport.map(c => c.colorHex), borderWidth: 0 }],
                }}
                options={{ maintainAspectRatio: false }}
              />
            </div>
          )}
        </div>
        <div className="card">
          <h3 style={{ marginBottom: 12 }}>12-Month Income vs Expense</h3>
          {data.incomeVsExpense.length === 0 ? <p style={{ color: 'var(--text-muted)' }}>No monthly data yet.</p> : (
            <div style={{ maxHeight: 260 }}>
              <Bar
                data={{
                  labels: data.incomeVsExpense.map(m => m.month),
                  datasets: [
                    { label: 'Income', data: data.incomeVsExpense.map(m => m.income), backgroundColor: '#10b981' },
                    { label: 'Expense', data: data.incomeVsExpense.map(m => m.expense), backgroundColor: '#ef4444' },
                  ],
                }}
                options={{ maintainAspectRatio: false }}
              />
            </div>
          )}
        </div>
      </div>

      <div className="card table-wrap">
        <h3 style={{ marginBottom: 12 }}>Budget Utilization</h3>
        <table>
          <thead><tr><th>Month</th><th>Category</th><th>Limit</th><th>Spent</th><th>Remaining</th><th>Status</th></tr></thead>
          <tbody>
            {data.budgetUtilization.map((b, i) => (
              <tr key={i}>
                <td>{b.month}</td>
                <td>{b.category}</td>
                <td>{formatMoney(b.limitAmount)}</td>
                <td>{formatMoney(b.spent)}</td>
                <td>{formatMoney(b.remaining)}</td>
                <td><span className={statusBadgeClass(b.status)}>{b.status} ({b.percentage}%)</span></td>
              </tr>
            ))}
            {data.budgetUtilization.length === 0 && <tr><td colSpan={6} style={{ color: 'var(--text-muted)' }}>No budgets set.</td></tr>}
          </tbody>
        </table>
      </div>

      <div className="grid-2">
        <div className="card table-wrap">
          <h3 style={{ marginBottom: 10 }}>Daily Expenses</h3>
          <table>
            <thead><tr><th>Date</th><th>Amount</th></tr></thead>
            <tbody>
              {data.daily.slice(0, 15).map(d => <tr key={d.date}><td>{d.date}</td><td>{formatMoney(d.amount)}</td></tr>)}
            </tbody>
          </table>
        </div>
        <div className="card table-wrap">
          <h3 style={{ marginBottom: 10 }}>Weekly &amp; Monthly Expenses</h3>
          <table>
            <thead><tr><th>Period</th><th>Amount</th></tr></thead>
            <tbody>
              {data.weekly.slice(0, 8).map(w => <tr key={w.week}><td>{w.week}</td><td>{formatMoney(w.amount)}</td></tr>)}
              {data.monthly.slice(0, 8).map(m => <tr key={m.month}><td>{m.month}</td><td>{formatMoney(m.amount)}</td></tr>)}
            </tbody>
          </table>
        </div>
      </div>
    </>
  );
}

export function CalendarPage() {
  const { formatMoney } = useAuth();
  const [month, setMonth] = useState(new Date().toISOString().slice(0, 7));
  const [cal, setCal] = useState<CalendarResponse | null>(() => getCachedData<CalendarResponse>(`calendar:${new Date().toISOString().slice(0, 7)}`) ?? null);
  const [selectedDay, setSelectedDay] = useState<CalendarResponse['days'][number] | null>(null);

  useEffect(() => {
    const cached = getCachedData<CalendarResponse>(`calendar:${month}`);
    if (cached) setCal(cached);
    fetchWithCache<CalendarResponse>(`calendar:${month}`, `/api/calendar?month=${month}`).then(res => {
      setCal(res);
      setSelectedDay(null);
    });
  }, [month]);

  if (!cal) return <PageSkeleton />;

  const blanks = Array.from({ length: cal.firstDayOfWeek - 1 });

  return (
    <>
      <div className="card" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
        <h3>Financial Calendar ({cal.month})</h3>
        <input className="input" style={{ width: 170 }} type="month" value={month} onChange={e => setMonth(e.target.value)} />
      </div>

      <div className="card">
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(7, 1fr)', gap: 8, marginBottom: 8, fontSize: 12, color: 'var(--text-muted)', textAlign: 'center' }}>
          {['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'].map(d => <div key={d}>{d}</div>)}
        </div>
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(7, 1fr)', gap: 8 }}>
          {blanks.map((_, i) => <div key={`b-${i}`} />)}
          {cal.days.map(d => (
            <button
              key={d.date}
              onClick={() => setSelectedDay(d)}
              style={{
                border: '1px solid var(--border)',
                borderRadius: 10,
                padding: 8,
                minHeight: 74,
                textAlign: 'left',
                background: selectedDay?.date === d.date ? 'rgba(16,185,129,0.14)' : 'var(--bg-elevated)',
                cursor: 'pointer',
              }}
            >
              <div style={{ fontWeight: 700, fontSize: 13 }}>{d.day}</div>
              {d.income > 0 && <div style={{ fontSize: 11, color: '#34d399' }}>+{formatMoney(d.income)}</div>}
              {d.expense > 0 && <div style={{ fontSize: 11, color: '#f87171' }}>-{formatMoney(d.expense)}</div>}
            </button>
          ))}
        </div>
      </div>

      {selectedDay && (
        <div className="card">
          <h4 style={{ marginBottom: 10 }}>Transactions on {selectedDay.date}</h4>
          {selectedDay.transactions.length === 0 ? (
            <p style={{ color: 'var(--text-muted)' }}>No transactions on this date.</p>
          ) : (
            <ul>
              {selectedDay.transactions.map(t => (
                <li key={t.id} style={{ marginBottom: 6 }}>
                  <strong>{t.category}</strong> — {t.description}: {t.type === 'INCOME' ? '+' : '-'}{formatMoney(t.amount)}
                </li>
              ))}
            </ul>
          )}
        </div>
      )}
    </>
  );
}

export function CategoriesPage() {
  const [items, setItems] = useState<CategoryItem[]>(() => getCachedData<CategoryItem[]>('categories') ?? []);
  const [name, setName] = useState('');
  const [type, setType] = useState<'EXPENSE' | 'INCOME' | 'BOTH'>('EXPENSE');
  const [colorHex, setColorHex] = useState('#10B981');
  const [error, setError] = useState('');

  const load = async (forceRefresh = false) => {
    if (forceRefresh) invalidateCachePrefixes('categories');
    const res = await fetchWithCache<CategoryItem[]>('categories', '/api/categories');
    setItems(res);
  };
  useEffect(() => { load().catch(e => setError(e.message)); }, []);

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    try {
      await apiRequest('/api/categories', {
        method: 'POST',
        body: JSON.stringify({ name, type, colorHex }),
      });
      setName('');
      invalidateCachePrefixes('categories', 'dashboard', 'reports');
      await load(true);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to create category.');
    }
  };

  const handleDelete = async (id: string) => {
    setError('');
    try {
      await apiRequest(`/api/categories/${id}`, { method: 'DELETE' });
      invalidateCachePrefixes('categories', 'dashboard', 'reports');
      await load(true);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Cannot delete category.');
    }
  };

  return (
    <>
      {error && <div className="error-banner">{error}</div>}
      <div className="card">
        <h3 style={{ marginBottom: 14 }}>Add Category</h3>
        <form onSubmit={handleCreate} className="form-grid">
          <div className="field"><label>Name</label><input className="input" required value={name} onChange={e => setName(e.target.value)} /></div>
          <div className="field"><label>Type</label><select className="select" value={type} onChange={e => setType(e.target.value as 'EXPENSE' | 'INCOME' | 'BOTH')}><option value="EXPENSE">Expense</option><option value="INCOME">Income</option><option value="BOTH">Both</option></select></div>
          <div className="field"><label>Color</label><input className="input" type="color" value={colorHex} onChange={e => setColorHex(e.target.value)} style={{ height: 40 }} /></div>
          <div style={{ display: 'flex', alignItems: 'flex-end' }}><button className="btn btn-primary" type="submit">Add Category</button></div>
        </form>
      </div>

      <div className="card table-wrap">
        <table>
          <thead><tr><th>Name</th><th>Type</th><th>Transactions</th><th>Budgets</th><th>Actions</th></tr></thead>
          <tbody>
            {items.map(c => (
              <tr key={c.id}>
                <td style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                  <span style={{ width: 12, height: 12, borderRadius: '50%', background: c.colorHex, display: 'inline-block' }} />
                  {c.name}
                </td>
                <td>{c.type}</td>
                <td>{c.transactionCount}</td>
                <td>{c.budgetCount}</td>
                <td><button className="btn btn-danger" onClick={() => void handleDelete(c.id)}>Delete</button></td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </>
  );
}

const CURRENCIES = [
  { code: 'INR', symbol: '₹' },
  { code: 'USD', symbol: '$' },
  { code: 'EUR', symbol: '€' },
  { code: 'GBP', symbol: '£' },
  { code: 'JPY', symbol: '¥' },
];

export function SettingsPage() {
  const { settings, refreshSettings } = useAuth();
  const [currencyCode, setCurrencyCode] = useState(settings.currencyCode);
  const [currencySymbol, setCurrencySymbol] = useState(settings.currencySymbol);
  const [theme, setTheme] = useState(settings.theme);
  const [dateFormat, setDateFormat] = useState(settings.dateFormat);
  const [userName, setUserName] = useState(settings.userName);
  const [identities, setIdentities] = useState<{ provider: string; verifiedEmail: string }[]>([]);
  const [msg, setMsg] = useState(() => {
    const p = new URLSearchParams(window.location.search);
    return p.get('google') === 'linked' ? 'Google account linked successfully.' : '';
  });
  const [error, setError] = useState(() => {
    const p = new URLSearchParams(window.location.search);
    const e = p.get('oauthError');
    return e ? `Google linking failed (${e}).` : '';
  });

  useEffect(() => {
    apiRequest<{ provider: string; verifiedEmail: string }[]>('/api/auth/identities')
      .then(setIdentities)
      .catch(() => {});
  }, []);

  useEffect(() => {
    setCurrencyCode(settings.currencyCode);
    setCurrencySymbol(settings.currencySymbol);
    setTheme(settings.theme);
    setDateFormat(settings.dateFormat);
    setUserName(settings.userName);
  }, [settings]);

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    setMsg(''); setError('');
    try {
      await apiRequest('/api/settings', {
        method: 'PUT',
        body: JSON.stringify({ currencyCode, currencySymbol, theme, dateFormat, userName }),
      });
      await refreshSettings();
      setMsg('Settings saved.');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Save failed.');
    }
  };

  const handleImport = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setMsg(''); setError('');
    try {
      const text = await file.text();
      const parsed = JSON.parse(text);
      const counts = await apiRequest<Record<string, number>>('/api/backup/import', {
        method: 'POST',
        body: JSON.stringify(parsed),
      });
      await refreshSettings();
      setMsg(`Imported: ${counts.transactions} transactions, ${counts.budgets} budgets, ${counts.categories} categories, ${counts.billReminders} bills.`);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Import failed.');
    }
  };

  return (
    <>
      {error && <div className="error-banner">{error}</div>}
      {msg && <div className="success-banner">{msg}</div>}
      <div className="card">
        <h3 style={{ marginBottom: 14 }}>Preferences</h3>
        <form onSubmit={handleSave} className="form-grid">
          <div className="field">
            <label>Display Name</label>
            <input className="input" required value={userName} onChange={e => setUserName(e.target.value)} />
          </div>
          <div className="field">
            <label>Currency</label>
            <select
              className="select"
              value={currencyCode}
              onChange={e => {
                const found = CURRENCIES.find(c => c.code === e.target.value);
                if (found) { setCurrencyCode(found.code); setCurrencySymbol(found.symbol); }
              }}
            >
              {CURRENCIES.map(c => <option key={c.code} value={c.code}>{c.code} ({c.symbol})</option>)}
            </select>
          </div>
          <div className="field">
            <label>Theme</label>
            <select className="select" value={theme} onChange={e => setTheme(e.target.value)}>
              <option value="Dark">Dark</option>
              <option value="Light">Light</option>
            </select>
          </div>
          <div className="field">
            <label>Date Format</label>
            <select className="select" value={dateFormat} onChange={e => setDateFormat(e.target.value)}>
              <option value="dd/MM/yyyy">dd/MM/yyyy</option>
              <option value="yyyy-MM-dd">yyyy-MM-dd</option>
              <option value="MM/dd/yyyy">MM/dd/yyyy</option>
            </select>
          </div>
          <div style={{ display: 'flex', alignItems: 'flex-end' }}>
            <button className="btn btn-primary" type="submit">Save Settings</button>
          </div>
        </form>
      </div>

      {false && (
        <div className="card">
          <h3 style={{ marginBottom: 8 }}>Connected Accounts</h3>
          <p style={{ fontSize: 14, color: 'var(--text-muted)', marginBottom: 14 }}>
            Link your Google account for one-click sign-in without merging separate accounts.
          </p>
          {identities.some(i => i.provider === 'GOOGLE') ? (
            <div className="badge badge-green">
              Google Linked ({identities.find(i => i.provider === 'GOOGLE')?.verifiedEmail})
            </div>
          ) : (
            <button
              className="btn btn-ghost"
              onClick={async () => {
                setError('');
                try {
                  const res = await apiRequest<{ authorizeUrl: string }>('/api/auth/google/link-intent', { method: 'POST' });
                  window.location.href = res.authorizeUrl;
                } catch (err) {
                  setError(err instanceof Error ? err.message : 'Could not initiate Google linking.');
                }
              }}
            >
              Link Google Account
            </button>
          )}
        </div>
      )}

      {false && (
        <div className="card">
          <h3 style={{ marginBottom: 8 }}>Data Backup &amp; Restore</h3>
          <p style={{ fontSize: 14, color: 'var(--text-muted)', marginBottom: 14 }}>
            Export all your account data as a JSON bundle or import a previously exported backup.
          </p>
          <div style={{ display: 'flex', gap: 12, flexWrap: 'wrap', alignItems: 'center' }}>
            <button className="btn btn-primary" onClick={() => void downloadFile('/api/backup/export', 'expense_manager_backup.json')}>
              Download JSON Backup
            </button>
            <label className="btn btn-ghost" style={{ cursor: 'pointer' }}>
              Import JSON Backup
              <input type="file" accept=".json,application/json" onChange={e => void handleImport(e)} style={{ display: 'none' }} />
            </label>
          </div>
        </div>
      )}
    </>
  );
}

export function AboutPage() {
  return (
    <div className="grid-2">
      <div className="card">
        <h3 style={{ marginBottom: 8 }}>ExpenseManager — Web Edition</h3>
        <p style={{ fontSize: 14, color: 'var(--text-muted)', marginBottom: 14 }}>
          Personal Expense &amp; Budget Manager built with complete multi-user isolation, real-time analytics,
          and cloud persistence.
        </p>
        <div style={{ display: 'flex', flexDirection: 'column', gap: 8, fontSize: 14 }}>
          <div><strong>Frontend:</strong> React 18, TypeScript, Vite, Chart.js</div>
          <div><strong>Backend:</strong> Java 21, Spring Boot 3.3.6, Flyway, JPA/Hibernate</div>
          <div><strong>Database:</strong> Neon PostgreSQL 18 (row-level user isolation)</div>
          <div><strong>Authentication:</strong> Firebase Authentication + Admin SDK verification</div>
        </div>
      </div>

      <div className="card">
        <h3 style={{ marginBottom: 8 }}>Included Modules</h3>
        <ul style={{ paddingLeft: 18, display: 'flex', flexDirection: 'column', gap: 6, fontSize: 14, color: 'var(--text-muted)' }}>
          <li>Dashboard with Income, Expense, Balance, Budget KPIs &amp; Financial Health Score</li>
          <li>Dedicated Add Income / Add Expense workflow with live preview</li>
          <li>Transaction History with Search, Type/Category/Date Filters, Sort, Edit &amp; Delete</li>
          <li>Monthly Category Budgets with utilization alerts &amp; progress tracking</li>
          <li>Savings Goals, Recurring Transactions &amp; Bill Reminders</li>
          <li>Reports &amp; Analytics with CSV/PDF export, Calendar &amp; JSON Backup/Restore</li>
        </ul>
      </div>
    </div>
  );
}
