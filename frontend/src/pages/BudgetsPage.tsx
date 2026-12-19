import React, { useEffect, useState } from 'react';
import { apiRequest } from '../api/client';
import { fetchWithCache, getCachedData, invalidateCachePrefixes, setCachedData } from '../api/dataCache';
import { useAuth } from '../context/AuthContext';
import { statusBadgeClass } from './DashboardPage';
import type { BudgetListResponse, CategoryItem } from '../types';

export function BudgetsPage() {
  const { formatMoney } = useAuth();
  const [month, setMonth] = useState(new Date().toISOString().slice(0, 7));
  const [data, setData] = useState<BudgetListResponse | null>(() => getCachedData<BudgetListResponse>(`budgets:${new Date().toISOString().slice(0, 7)}`) ?? null);
  const [categories, setCategories] = useState<CategoryItem[]>(() => (getCachedData<CategoryItem[]>('categories') ?? []).filter(c => c.type === 'EXPENSE' || c.type === 'BOTH'));
  const [category, setCategory] = useState('Food');
  const [limitAmount, setLimitAmount] = useState('');
  const [error, setError] = useState('');

  const shiftMonth = (delta: number) => {
    const [y, m] = month.split('-').map(Number);
    const d = new Date(y, m - 1 + delta, 1);
    setMonth(`${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`);
  };

  const load = async (forceRefresh = false) => {
    if (forceRefresh) invalidateCachePrefixes('budgets', 'categories');
    const [bRes, cRes] = await Promise.all([
      fetchWithCache<BudgetListResponse>(`budgets:${month}`, `/api/budgets?month=${month}`),
      fetchWithCache<CategoryItem[]>('categories', '/api/categories'),
    ]);
    setData(bRes);
    setCategories(cRes.filter(c => c.type === 'EXPENSE' || c.type === 'BOTH'));
  };

  useEffect(() => {
    const cached = getCachedData<BudgetListResponse>(`budgets:${month}`);
    if (cached) setData(cached);
    load().catch(e => setError(e instanceof Error ? e.message : 'Failed to load budgets.'));
  }, [month]);

  const handleSave = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    try {
      const updated = await apiRequest<BudgetListResponse>('/api/budgets', {
        method: 'POST',
        body: JSON.stringify({ category, month, limitAmount: Number(limitAmount) }),
      });
      setData(updated);
      setCachedData(`budgets:${month}`, updated);
      invalidateCachePrefixes('dashboard', 'reports');
      setLimitAmount('');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to save budget.');
    }
  };

  const handleDelete = async (id: string) => {
    setError('');
    try {
      await apiRequest(`/api/budgets/${id}`, { method: 'DELETE' });
      invalidateCachePrefixes('budgets', 'dashboard', 'reports');
      await load(true);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to delete budget.');
    }
  };

  return (
    <>
      {error && <div className="error-banner">{error}</div>}
      <div className="card">
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 14, flexWrap: 'wrap', gap: 10 }}>
          <h3>Set Monthly Category Budget</h3>
          <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
            <button className="btn btn-ghost" type="button" onClick={() => shiftMonth(-1)}>← Prev</button>
            <input className="input" style={{ width: 170 }} type="month" value={month} onChange={e => setMonth(e.target.value)} />
            <button className="btn btn-ghost" type="button" onClick={() => shiftMonth(1)}>Next →</button>
          </div>
        </div>
        <form onSubmit={handleSave} className="form-grid">
          <div className="field">
            <label>Category</label>
            <select className="select" value={category} onChange={e => setCategory(e.target.value)}>
              {categories.map(c => <option key={c.id} value={c.name}>{c.name}</option>)}
            </select>
          </div>
          <div className="field">
            <label>Monthly Limit</label>
            <input className="input" type="number" step="0.01" min="0.01" required value={limitAmount} onChange={e => setLimitAmount(e.target.value)} />
          </div>
          <div style={{ display: 'flex', alignItems: 'flex-end' }}>
            <button className="btn btn-primary" type="submit">Save Budget</button>
          </div>
        </form>
      </div>

      {data && (
        <div className="grid-4">
          <div className="card"><div style={{ fontSize: 12, color: 'var(--text-muted)' }}>TOTAL BUDGET</div><div style={{ fontSize: 22, fontWeight: 700 }}>{formatMoney(data.totalBudget)}</div></div>
          <div className="card"><div style={{ fontSize: 12, color: 'var(--text-muted)' }}>TOTAL SPENT</div><div style={{ fontSize: 22, fontWeight: 700 }}>{formatMoney(data.totalSpent)}</div></div>
          <div className="card"><div style={{ fontSize: 12, color: 'var(--text-muted)' }}>REMAINING</div><div style={{ fontSize: 22, fontWeight: 700 }}>{formatMoney(data.remainingBudget)}</div></div>
        </div>
      )}

      <div className="card">
        <h3 style={{ marginBottom: 14 }}>Budgets for {month}</h3>
        <div style={{ display: 'flex', flexDirection: 'column', gap: 16 }}>
          {data?.items.map(b => (
            <div key={b.id} style={{ borderBottom: '1px solid var(--border)', paddingBottom: 12 }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 6 }}>
                <div>
                  <strong>{b.category}</strong>
                  <span style={{ color: 'var(--text-muted)', marginLeft: 10, fontSize: 13 }}>
                    {formatMoney(b.spent)} / {formatMoney(b.limitAmount)} (Remaining: {formatMoney(b.remaining)})
                  </span>
                </div>
                <div style={{ display: 'flex', gap: 8, alignItems: 'center' }}>
                  <span className={statusBadgeClass(b.status)}>{b.status} ({b.percentage}%)</span>
                  <button className="btn btn-danger" onClick={() => void handleDelete(b.id)}>Delete</button>
                </div>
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
          {data?.items.length === 0 && <p style={{ color: 'var(--text-muted)' }}>No budgets configured for {month}.</p>}
        </div>
      </div>
    </>
  );
}
