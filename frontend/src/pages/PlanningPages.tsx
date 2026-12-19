import React, { useEffect, useState } from 'react';
import { apiRequest } from '../api/client';
import { fetchWithCache, getCachedData, invalidateCachePrefixes, setCachedData } from '../api/dataCache';
import { useAuth } from '../context/AuthContext';
import type { BillReminderItem, CategoryItem, RecurringItem, SavingsGoalItem } from '../types';

export function GoalsPage() {
  const { formatMoney } = useAuth();
  const [goals, setGoals] = useState<SavingsGoalItem[]>(() => getCachedData<SavingsGoalItem[]>('goals') ?? []);
  const [name, setName] = useState('');
  const [targetAmount, setTargetAmount] = useState('');
  const [currentAmount, setCurrentAmount] = useState('0');
  const [targetDate, setTargetDate] = useState('');
  const [contrib, setContrib] = useState<Record<string, string>>({});
  const [error, setError] = useState('');

  const load = async (forceRefresh = false) => {
    if (forceRefresh) invalidateCachePrefixes('goals');
    const data = await fetchWithCache<SavingsGoalItem[]>('goals', '/api/goals');
    setGoals(data);
  };
  useEffect(() => { load().catch(e => setError(e.message)); }, []);

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    try {
      await apiRequest('/api/goals', {
        method: 'POST',
        body: JSON.stringify({
          name,
          targetAmount: Number(targetAmount),
          currentAmount: Number(currentAmount || 0),
          targetDate: targetDate || null,
        }),
      });
      setName(''); setTargetAmount(''); setCurrentAmount('0'); setTargetDate('');
      invalidateCachePrefixes('goals', 'dashboard');
      await load(true);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to create goal.');
    }
  };

  const handleContribute = async (id: string) => {
    const amt = Number(contrib[id] || 0);
    if (amt <= 0) return;
    setError('');
    try {
      const updated = await apiRequest<SavingsGoalItem[]>(`/api/goals/${id}/contribute`, {
        method: 'POST',
        body: JSON.stringify({ amount: amt }),
      });
      setGoals(updated);
      setCachedData('goals', updated);
      invalidateCachePrefixes('dashboard');
      setContrib({ ...contrib, [id]: '' });
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to add contribution.');
    }
  };

  const handleDeleteGoal = async (id: string) => {
    setError('');
    try {
      await apiRequest(`/api/goals/${id}`, { method: 'DELETE' });
      invalidateCachePrefixes('goals', 'dashboard');
      await load(true);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to delete goal.');
    }
  };

  return (
    <>
      {error && <div className="error-banner">{error}</div>}
      <div className="card">
        <h3 style={{ marginBottom: 14 }}>New Savings Goal</h3>
        <form onSubmit={handleCreate} className="form-grid">
          <div className="field"><label>Goal Name</label><input className="input" required value={name} onChange={e => setName(e.target.value)} /></div>
          <div className="field"><label>Target Amount</label><input className="input" type="number" step="0.01" min="0.01" required value={targetAmount} onChange={e => setTargetAmount(e.target.value)} /></div>
          <div className="field"><label>Initial Saved</label><input className="input" type="number" step="0.01" min="0" value={currentAmount} onChange={e => setCurrentAmount(e.target.value)} /></div>
          <div className="field"><label>Target Date</label><input className="input" type="date" value={targetDate} onChange={e => setTargetDate(e.target.value)} /></div>
          <div style={{ display: 'flex', alignItems: 'flex-end' }}><button className="btn btn-primary" type="submit">Create Goal</button></div>
        </form>
      </div>

      <div className="grid-2">
        {goals.map(g => (
          <div className="card" key={g.id}>
            <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 8 }}>
              <h4>{g.name}</h4>
              <span className="badge badge-green">{g.percentage}%</span>
            </div>
            <div style={{ fontSize: 14, color: 'var(--text-muted)', marginBottom: 8 }}>
              {formatMoney(g.currentAmount)} / {formatMoney(g.targetAmount)} {g.targetDate ? `• Target: ${g.targetDate}` : ''}
            </div>
            <div className="progress-track" style={{ marginBottom: 12 }}>
              <div className="progress-fill" style={{ width: `${Math.min(100, g.percentage)}%`, background: '#10b981' }} />
            </div>
            <div style={{ display: 'flex', gap: 8 }}>
              <input className="input" type="number" step="0.01" min="0.01" placeholder="Add contribution" value={contrib[g.id] || ''} onChange={e => setContrib({ ...contrib, [g.id]: e.target.value })} />
              <button className="btn btn-primary" onClick={() => void handleContribute(g.id)}>Add</button>
              <button className="btn btn-danger" onClick={() => void handleDeleteGoal(g.id)}>Delete</button>
            </div>
          </div>
        ))}
      </div>
      {goals.length === 0 && (
        <div className="card">
          <p style={{ color: 'var(--text-muted)' }}>No savings goals created yet. Add one above to start tracking your progress.</p>
        </div>
      )}
    </>
  );
}

export function RecurringPage() {
  const { formatMoney } = useAuth();
  const [items, setItems] = useState<RecurringItem[]>(() => getCachedData<RecurringItem[]>('recurring') ?? []);
  const [categories, setCategories] = useState<CategoryItem[]>(() => getCachedData<CategoryItem[]>('categories') ?? []);
  const [type, setType] = useState<'INCOME' | 'EXPENSE'>('EXPENSE');
  const [category, setCategory] = useState('Bills');
  const [paymentMethod, setPaymentMethod] = useState('Bank Transfer');
  const [amount, setAmount] = useState('');
  const [description, setDescription] = useState('');
  const [frequency, setFrequency] = useState<'DAILY' | 'WEEKLY' | 'MONTHLY'>('MONTHLY');
  const [startDate, setStartDate] = useState(new Date().toISOString().slice(0, 10));
  const [error, setError] = useState('');

  const load = async (forceRefresh = false) => {
    if (forceRefresh) invalidateCachePrefixes('recurring', 'categories');
    const [r, c] = await Promise.all([
      fetchWithCache<RecurringItem[]>('recurring', '/api/recurring'),
      fetchWithCache<CategoryItem[]>('categories', '/api/categories'),
    ]);
    setItems(r);
    setCategories(c);
  };
  useEffect(() => { load().catch(e => setError(e.message)); }, []);

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    try {
      await apiRequest('/api/recurring', {
        method: 'POST',
        body: JSON.stringify({ type, category, paymentMethod, amount: Number(amount), description, frequency, startDate }),
      });
      setAmount(''); setDescription('');
      await load(true);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to create recurring rule.');
    }
  };

  return (
    <>
      {error && <div className="error-banner">{error}</div>}
      <div className="card">
        <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 14 }}>
          <h3>Create Recurring Transaction</h3>
          <button className="btn btn-ghost" onClick={() => void apiRequest('/api/recurring/process', { method: 'POST' }).then(() => { invalidateCachePrefixes('dashboard', 'transactions', 'budgets', 'reports'); return load(true); }).catch(err => setError(err instanceof Error ? err.message : 'Process failed.'))}>
            Process Due Now
          </button>
        </div>
        <form onSubmit={handleCreate} className="form-grid">
          <div className="field"><label>Type</label><select className="select" value={type} onChange={e => setType(e.target.value as 'INCOME' | 'EXPENSE')}><option value="EXPENSE">Expense</option><option value="INCOME">Income</option></select></div>
          <div className="field"><label>Category</label><select className="select" value={category} onChange={e => setCategory(e.target.value)}>{categories.map(c => <option key={c.id} value={c.name}>{c.name}</option>)}</select></div>
          <div className="field"><label>Method</label><input className="input" value={paymentMethod} onChange={e => setPaymentMethod(e.target.value)} /></div>
          <div className="field"><label>Amount</label><input className="input" type="number" step="0.01" min="0.01" required value={amount} onChange={e => setAmount(e.target.value)} /></div>
          <div className="field"><label>Description</label><input className="input" required value={description} onChange={e => setDescription(e.target.value)} /></div>
          <div className="field"><label>Frequency</label><select className="select" value={frequency} onChange={e => setFrequency(e.target.value as 'DAILY' | 'WEEKLY' | 'MONTHLY')}><option value="DAILY">Daily</option><option value="WEEKLY">Weekly</option><option value="MONTHLY">Monthly</option></select></div>
          <div className="field"><label>Start Date</label><input className="input" type="date" required value={startDate} onChange={e => setStartDate(e.target.value)} /></div>
          <div style={{ display: 'flex', alignItems: 'flex-end' }}><button className="btn btn-primary" type="submit">Save Schedule</button></div>
        </form>
      </div>

      <div className="card table-wrap">
        <table>
          <thead><tr><th>Description</th><th>Type</th><th>Category</th><th>Frequency</th><th>Amount</th><th>Status</th><th>Actions</th></tr></thead>
          <tbody>
            {items.map(r => (
              <tr key={r.id}>
                <td>{r.description}</td>
                <td>{r.typeLabel}</td>
                <td>{r.category}</td>
                <td>{r.frequencyLabel}</td>
                <td>{formatMoney(r.amount)}</td>
                <td><span className={`badge ${r.active ? 'badge-green' : 'badge-slate'}`}>{r.active ? 'Active' : 'Paused'}</span></td>
                <td style={{ display: 'flex', gap: 8 }}>
                  <button className="btn btn-ghost" onClick={() => void apiRequest(`/api/recurring/${r.id}/toggle`, { method: 'PATCH' }).then(() => load(true)).catch(err => setError(err instanceof Error ? err.message : 'Toggle failed.'))}>
                    {r.active ? 'Pause' : 'Resume'}
                  </button>
                  <button className="btn btn-danger" onClick={() => void apiRequest(`/api/recurring/${r.id}`, { method: 'DELETE' }).then(() => load(true)).catch(err => setError(err instanceof Error ? err.message : 'Delete failed.'))}>Delete</button>
                </td>
              </tr>
            ))}
            {items.length === 0 && (
              <tr><td colSpan={7} style={{ color: 'var(--text-muted)', textAlign: 'center' }}>No recurring transactions scheduled yet.</td></tr>
            )}
          </tbody>
        </table>
      </div>
    </>
  );
}

export function BillsPage() {
  const { formatMoney } = useAuth();
  const [bills, setBills] = useState<BillReminderItem[]>(() => getCachedData<BillReminderItem[]>('bills') ?? []);
  const [categories, setCategories] = useState<CategoryItem[]>(() => getCachedData<CategoryItem[]>('categories') ?? []);
  const [title, setTitle] = useState('');
  const [category, setCategory] = useState('Bills');
  const [amount, setAmount] = useState('');
  const [dueDate, setDueDate] = useState(new Date().toISOString().slice(0, 10));
  const [error, setError] = useState('');

  const load = async (forceRefresh = false) => {
    if (forceRefresh) invalidateCachePrefixes('bills', 'categories');
    const [b, c] = await Promise.all([
      fetchWithCache<BillReminderItem[]>('bills', '/api/bills'),
      fetchWithCache<CategoryItem[]>('categories', '/api/categories'),
    ]);
    setBills(b);
    setCategories(c);
  };
  useEffect(() => { load().catch(e => setError(e.message)); }, []);

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    try {
      const updated = await apiRequest<BillReminderItem[]>('/api/bills', {
        method: 'POST',
        body: JSON.stringify({ title, category, amount: Number(amount), dueDate }),
      });
      setBills(updated);
      setCachedData('bills', updated);
      invalidateCachePrefixes('dashboard');
      setTitle(''); setAmount('');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to create bill reminder.');
    }
  };

  const handleMarkPaid = async (id: string) => {
    setError('');
    try {
      const updated = await apiRequest<BillReminderItem[]>(`/api/bills/${id}/pay`, { method: 'PATCH' });
      setBills(updated);
      setCachedData('bills', updated);
      invalidateCachePrefixes('dashboard');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to mark bill paid.');
    }
  };

  const handleDeleteBill = async (id: string) => {
    setError('');
    try {
      await apiRequest(`/api/bills/${id}`, { method: 'DELETE' });
      invalidateCachePrefixes('bills', 'dashboard');
      await load(true);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to delete bill.');
    }
  };

  return (
    <>
      {error && <div className="error-banner">{error}</div>}
      <div className="card">
        <h3 style={{ marginBottom: 14 }}>Add Bill Reminder</h3>
        <form onSubmit={handleCreate} className="form-grid">
          <div className="field"><label>Title</label><input className="input" required value={title} onChange={e => setTitle(e.target.value)} /></div>
          <div className="field"><label>Category</label><select className="select" value={category} onChange={e => setCategory(e.target.value)}>{categories.map(c => <option key={c.id} value={c.name}>{c.name}</option>)}</select></div>
          <div className="field"><label>Amount</label><input className="input" type="number" step="0.01" min="0.01" required value={amount} onChange={e => setAmount(e.target.value)} /></div>
          <div className="field"><label>Due Date</label><input className="input" type="date" required value={dueDate} onChange={e => setDueDate(e.target.value)} /></div>
          <div style={{ display: 'flex', alignItems: 'flex-end' }}><button className="btn btn-primary" type="submit">Add Bill</button></div>
        </form>
      </div>

      <div className="card table-wrap">
        <table>
          <thead><tr><th>Bill</th><th>Category</th><th>Due Date</th><th>Amount</th><th>Status</th><th>Actions</th></tr></thead>
          <tbody>
            {bills.map(b => (
              <tr key={b.id}>
                <td>{b.title}</td>
                <td>{b.category}</td>
                <td>{b.dueDate}</td>
                <td>{formatMoney(b.amount)}</td>
                <td>
                  {b.paid ? <span className="badge badge-green">Paid ({b.paidDate})</span>
                    : b.overdue ? <span className="badge badge-red">Overdue</span>
                    : <span className="badge badge-amber">Pending</span>}
                </td>
                <td style={{ display: 'flex', gap: 8 }}>
                  {!b.paid && <button className="btn btn-primary" onClick={() => void handleMarkPaid(b.id)}>Mark Paid</button>}
                  <button className="btn btn-danger" onClick={() => void handleDeleteBill(b.id)}>Delete</button>
                </td>
              </tr>
            ))}
            {bills.length === 0 && (
              <tr><td colSpan={6} style={{ color: 'var(--text-muted)', textAlign: 'center' }}>No bill reminders added yet.</td></tr>
            )}
          </tbody>
        </table>
      </div>
    </>
  );
}
