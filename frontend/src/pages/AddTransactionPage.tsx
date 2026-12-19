import React, { useEffect, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { apiRequest } from '../api/client';
import { fetchWithCache, getCachedData, invalidateCachePrefixes } from '../api/dataCache';
import { useAuth } from '../context/AuthContext';
import type { CategoryItem } from '../types';

export function AddTransactionPage() {
  const { settings, formatMoney } = useAuth();
  const navigate = useNavigate();
  const [params] = useSearchParams();

  const initialType = params.get('type')?.toUpperCase() === 'INCOME' ? 'INCOME' : 'EXPENSE';
  const [type, setType] = useState<'INCOME' | 'EXPENSE'>(initialType);
  const [categories, setCategories] = useState<CategoryItem[]>(() => getCachedData<CategoryItem[]>('categories') ?? []);
  const [date, setDate] = useState(new Date().toISOString().slice(0, 10));
  const [category, setCategory] = useState(initialType === 'INCOME' ? 'Salary' : 'Food');
  const [paymentMethod, setPaymentMethod] = useState(initialType === 'INCOME' ? 'Bank Transfer' : 'Cash');
  const [amount, setAmount] = useState('');
  const [description, setDescription] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  useEffect(() => {
    fetchWithCache<CategoryItem[]>('categories', '/api/categories')
      .then(setCategories)
      .catch(e => setError(e instanceof Error ? e.message : 'Failed to load categories.'));
  }, []);

  const filteredCategories = categories.filter(c => c.type === 'BOTH' || c.type === type);

  useEffect(() => {
    if (filteredCategories.length === 0) return;
    if (!filteredCategories.some(c => c.name === category)) {
      setCategory(filteredCategories[0].name);
    }
  }, [type, categories]);

  const handleTypeSwitch = (nextType: 'INCOME' | 'EXPENSE') => {
    setType(nextType);
    setSuccess('');
    setError('');
    if (nextType === 'INCOME' && paymentMethod === 'Cash') {
      setPaymentMethod('Bank Transfer');
    }
  };

  const resetForm = () => {
    setDate(new Date().toISOString().slice(0, 10));
    setAmount('');
    setDescription('');
    setError('');
    if (filteredCategories.length > 0) {
      setCategory(filteredCategories[0].name);
    }
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    setSuccess('');
    const parsedAmount = Number(amount);
    if (!Number.isFinite(parsedAmount) || parsedAmount <= 0) {
      setError('Enter a valid amount greater than 0.');
      return;
    }
    if (!description.trim()) {
      setError('Description is required.');
      return;
    }
    setBusy(true);
    try {
      await apiRequest('/api/transactions', {
        method: 'POST',
        body: JSON.stringify({
          date,
          type,
          category,
          paymentMethod,
          amount: parsedAmount,
          description: description.trim(),
        }),
      });
      invalidateCachePrefixes('dashboard', 'transactions', 'budgets', 'reports', 'calendar', 'categories');
      setSuccess(`${type === 'INCOME' ? 'Income' : 'Expense'} saved successfully.`);
      setAmount('');
      setDescription('');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to save transaction.');
    } finally {
      setBusy(false);
    }
  };

  const previewAmount = Number(amount) > 0 ? Number(amount) : 0;

  return (
    <>
      {error && <div className="error-banner">{error}</div>}
      {success && (
        <div className="success-banner" style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: 12 }}>
          <span>{success}</span>
          <div style={{ display: 'flex', gap: 8 }}>
            <button className="btn btn-ghost" type="button" onClick={() => navigate('/dashboard')}>View Dashboard</button>
            <button className="btn btn-ghost" type="button" onClick={() => navigate('/transactions')}>View History</button>
          </div>
        </div>
      )}

      <div className="grid-2">
        <div className="card">
          <h3 style={{ marginBottom: 4 }}>Record {type === 'INCOME' ? 'Income' : 'Expense'}</h3>
          <p style={{ color: 'var(--text-muted)', fontSize: 13, marginBottom: 16 }}>
            Enter {type === 'INCOME' ? 'income' : 'expense'} details below. Totals, budgets, and charts update automatically.
          </p>

          <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 8, marginBottom: 18 }}>
            <button
              type="button"
              className="btn"
              onClick={() => handleTypeSwitch('EXPENSE')}
              style={{
                justifyContent: 'center',
                fontWeight: 600,
                background: type === 'EXPENSE' ? '#ef4444' : 'transparent',
                color: type === 'EXPENSE' ? '#ffffff' : 'var(--text-muted)',
                border: `1px solid ${type === 'EXPENSE' ? '#ef4444' : 'var(--border)'}`,
              }}
            >
              Add Expense
            </button>
            <button
              type="button"
              className="btn"
              onClick={() => handleTypeSwitch('INCOME')}
              style={{
                justifyContent: 'center',
                fontWeight: 600,
                background: type === 'INCOME' ? '#10b981' : 'transparent',
                color: type === 'INCOME' ? '#ffffff' : 'var(--text-muted)',
                border: `1px solid ${type === 'INCOME' ? '#10b981' : 'var(--border)'}`,
              }}
            >
              Add Income
            </button>
          </div>

          <form onSubmit={handleSubmit} style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
            <div className="field">
              <label>Amount ({settings.currencySymbol || '₹'})</label>
              <input
                className="input"
                type="number"
                step="0.01"
                min="0.01"
                required
                placeholder="0.00"
                value={amount}
                onChange={e => setAmount(e.target.value)}
                style={{ fontSize: 22, fontWeight: 700 }}
              />
            </div>

            <div className="form-grid">
              <div className="field">
                <label>{type === 'INCOME' ? 'Income Category' : 'Expense Category'}</label>
                <select className="select" value={category} onChange={e => setCategory(e.target.value)} required>
                  {filteredCategories.map(c => (
                    <option key={c.id} value={c.name}>{c.name}</option>
                  ))}
                </select>
              </div>
              <div className="field">
                <label>Date</label>
                <input className="input" type="date" required value={date} onChange={e => setDate(e.target.value)} />
              </div>
            </div>

            <div className="field">
              <label>Payment Method</label>
              <select className="select" value={paymentMethod} onChange={e => setPaymentMethod(e.target.value)}>
                <option value="Cash">Cash</option>
                <option value="UPI">UPI</option>
                <option value="Card">Card</option>
                <option value="Bank Transfer">Bank Transfer</option>
              </select>
            </div>

            <div className="field">
              <label>Description</label>
              <input
                className="input"
                required
                maxLength={500}
                placeholder={type === 'INCOME' ? 'e.g., Monthly Salary, Freelance Payout' : 'e.g., Groceries, Electricity Bill'}
                value={description}
                onChange={e => setDescription(e.target.value)}
              />
            </div>

            <div style={{ display: 'flex', gap: 10, marginTop: 4 }}>
              <button className="btn btn-primary" type="submit" disabled={busy}>
                {busy ? 'Saving...' : `Save ${type === 'INCOME' ? 'Income' : 'Expense'}`}
              </button>
              <button className="btn btn-ghost" type="button" onClick={resetForm} disabled={busy}>
                Clear
              </button>
              <button className="btn btn-ghost" type="button" onClick={() => navigate('/dashboard')} disabled={busy}>
                Cancel
              </button>
            </div>
          </form>
        </div>

        <div className="card" style={{ display: 'flex', flexDirection: 'column', justifyContent: 'space-between' }}>
          <div>
            <h3 style={{ marginBottom: 14 }}>Live Transaction Preview</h3>
            <div style={{ border: '1px solid var(--border)', borderRadius: 12, padding: 18 }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 14 }}>
                <span className={`badge ${type === 'INCOME' ? 'badge-green' : 'badge-red'}`}>
                  {type === 'INCOME' ? 'Income' : 'Expense'}
                </span>
                <span style={{ fontSize: 13, color: 'var(--text-muted)' }}>{date || '—'}</span>
              </div>
              <div style={{ fontSize: 28, fontWeight: 700, color: type === 'INCOME' ? '#34d399' : '#f87171', marginBottom: 12 }}>
                {type === 'INCOME' ? '+' : '-'}{formatMoney(previewAmount)}
              </div>
              <div style={{ display: 'flex', flexDirection: 'column', gap: 8, fontSize: 14 }}>
                <div><strong>Category:</strong> {category || '—'}</div>
                <div><strong>Payment Method:</strong> {paymentMethod}</div>
                <div><strong>Description:</strong> {description.trim() || 'No description entered yet'}</div>
              </div>
            </div>
          </div>
          <p style={{ fontSize: 12, color: 'var(--text-muted)', marginTop: 16 }}>
            Saved transactions are isolated to your authenticated account and immediately reflected across Dashboard, Budgets, Reports, and Calendar.
          </p>
        </div>
      </div>
    </>
  );
}
