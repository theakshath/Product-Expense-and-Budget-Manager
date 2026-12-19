import React, { useEffect, useState } from 'react';
import { apiRequest } from '../api/client';
import { fetchWithCache, getCachedData, invalidateCachePrefixes } from '../api/dataCache';
import { useAuth } from '../context/AuthContext';
import type { CategoryItem, TransactionItem, TransactionListResponse } from '../types';

export function TransactionsPage() {
  const { formatMoney } = useAuth();
  const [query, setQuery] = useState('');
  const [debouncedQuery, setDebouncedQuery] = useState('');
  const [typeFilter, setTypeFilter] = useState('All');
  const [catFilter, setCatFilter] = useState('All');
  const [fromDate, setFromDate] = useState('');
  const [toDate, setToDate] = useState('');
  const [sortBy, setSortBy] = useState('Date (Newest)');

  const initialParams = new URLSearchParams({ query: '', type: 'All', category: 'All', sort: 'Date (Newest)' }).toString();
  const [data, setData] = useState<TransactionListResponse | null>(() => getCachedData<TransactionListResponse>(`transactions:${initialParams}`) ?? null);
  const [categories, setCategories] = useState<CategoryItem[]>(() => getCachedData<CategoryItem[]>('categories') ?? []);
  const [error, setError] = useState('');

  // Form
  const [editingId, setEditingId] = useState<string | null>(null);
  const [date, setDate] = useState(new Date().toISOString().slice(0, 10));
  const [type, setType] = useState<'INCOME' | 'EXPENSE'>('EXPENSE');
  const [category, setCategory] = useState('Food');
  const [paymentMethod, setPaymentMethod] = useState('Cash');
  const [amount, setAmount] = useState('');
  const [description, setDescription] = useState('');

  useEffect(() => {
    const timer = setTimeout(() => setDebouncedQuery(query), 250);
    return () => clearTimeout(timer);
  }, [query]);

  const buildQueryString = () => {
    const params = new URLSearchParams({ query: debouncedQuery, type: typeFilter, category: catFilter, sort: sortBy });
    if (fromDate) params.set('from', fromDate);
    if (toDate) params.set('to', toDate);
    return params.toString();
  };

  const load = async (forceRefresh = false) => {
    const qs = buildQueryString();
    const txKey = `transactions:${qs}`;
    if (forceRefresh) {
      invalidateCachePrefixes('transactions', 'categories');
    }
    const [txRes, catRes] = await Promise.all([
      fetchWithCache<TransactionListResponse>(txKey, `/api/transactions?${qs}`),
      fetchWithCache<CategoryItem[]>('categories', '/api/categories'),
    ]);
    setData(txRes);
    setCategories(catRes);
  };

  useEffect(() => {
    const qs = buildQueryString();
    const cached = getCachedData<TransactionListResponse>(`transactions:${qs}`);
    if (cached) setData(cached);
    load().catch(e => setError(e instanceof Error ? e.message : 'Failed to load transactions.'));
  }, [debouncedQuery, typeFilter, catFilter, fromDate, toDate, sortBy]);

  const resetForm = () => {
    setEditingId(null);
    setDate(new Date().toISOString().slice(0, 10));
    setType('EXPENSE');
    setCategory('Food');
    setPaymentMethod('Cash');
    setAmount('');
    setDescription('');
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    try {
      const payload = { date, type, category, paymentMethod, amount: Number(amount), description };
      if (editingId) {
        await apiRequest(`/api/transactions/${editingId}`, { method: 'PUT', body: JSON.stringify(payload) });
      } else {
        await apiRequest('/api/transactions', { method: 'POST', body: JSON.stringify(payload) });
      }
      invalidateCachePrefixes('dashboard', 'transactions', 'budgets', 'reports', 'calendar', 'categories');
      resetForm();
      await load(true);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Save failed.');
    }
  };

  const startEdit = (t: TransactionItem) => {
    setEditingId(t.id);
    setDate(t.date);
    setType(t.type);
    setCategory(t.category);
    setPaymentMethod(t.paymentMethod);
    setAmount(String(t.amount));
    setDescription(t.description);
  };

  const handleDelete = async (id: string) => {
    if (!confirm('Delete this transaction?')) return;
    setError('');
    try {
      await apiRequest(`/api/transactions/${id}`, { method: 'DELETE' });
      invalidateCachePrefixes('dashboard', 'transactions', 'budgets', 'reports', 'calendar', 'categories');
      await load(true);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Delete failed.');
    }
  };

  const formCategories = categories.filter(c => c.type === 'BOTH' || c.type === type);

  useEffect(() => {
    if (formCategories.length > 0 && !formCategories.some(c => c.name === category)) {
      setCategory(formCategories[0].name);
    }
  }, [type, categories]);

  return (
    <>
      {error && <div className="error-banner">{error}</div>}
      <div className="card">
        <h3 style={{ marginBottom: 14 }}>{editingId ? 'Edit Transaction' : 'Add Transaction'}</h3>
        <form onSubmit={handleSubmit} className="form-grid">
          <div className="field">
            <label>Date</label>
            <input className="input" type="date" required value={date} onChange={e => setDate(e.target.value)} />
          </div>
          <div className="field">
            <label>Type</label>
            <select className="select" value={type} onChange={e => setType(e.target.value as 'INCOME' | 'EXPENSE')}>
              <option value="EXPENSE">Expense</option>
              <option value="INCOME">Income</option>
            </select>
          </div>
          <div className="field">
            <label>Category</label>
            <select className="select" value={category} onChange={e => setCategory(e.target.value)}>
              {formCategories.map(c => <option key={c.id} value={c.name}>{c.name}</option>)}
            </select>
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
            <label>Amount</label>
            <input className="input" type="number" step="0.01" min="0.01" required value={amount} onChange={e => setAmount(e.target.value)} />
          </div>
          <div className="field">
            <label>Description</label>
            <input className="input" required value={description} onChange={e => setDescription(e.target.value)} />
          </div>
          <div style={{ display: 'flex', alignItems: 'flex-end', gap: 8 }}>
            <button className="btn btn-primary" type="submit">{editingId ? 'Update' : 'Add'}</button>
            <button className="btn btn-ghost" type="button" onClick={resetForm}>{editingId ? 'Cancel' : 'Clear'}</button>
          </div>
        </form>
      </div>

      <div className="card">
        <div className="form-grid" style={{ marginBottom: 16 }}>
          <div className="field">
            <label>Search</label>
            <input className="input" placeholder="Description, category, date..." value={query} onChange={e => setQuery(e.target.value)} />
          </div>
          <div className="field">
            <label>Type</label>
            <select className="select" value={typeFilter} onChange={e => setTypeFilter(e.target.value)}>
              <option value="All">All</option>
              <option value="Income">Income</option>
              <option value="Expense">Expense</option>
            </select>
          </div>
          <div className="field">
            <label>Category</label>
            <select className="select" value={catFilter} onChange={e => setCatFilter(e.target.value)}>
              <option value="All">All</option>
              {categories.map(c => <option key={c.id} value={c.name}>{c.name}</option>)}
            </select>
          </div>
          <div className="field">
            <label>From</label>
            <input className="input" type="date" value={fromDate} onChange={e => setFromDate(e.target.value)} />
          </div>
          <div className="field">
            <label>To</label>
            <input className="input" type="date" value={toDate} onChange={e => setToDate(e.target.value)} />
          </div>
          <div className="field">
            <label>Sort By</label>
            <select className="select" value={sortBy} onChange={e => setSortBy(e.target.value)}>
              <option value="Date (Newest)">Date (Newest)</option>
              <option value="Date (Oldest)">Date (Oldest)</option>
              <option value="Amount (High-Low)">Amount (High-Low)</option>
              <option value="Amount (Low-High)">Amount (Low-High)</option>
            </select>
          </div>
        </div>

        {data && (
          <div style={{ display: 'flex', gap: 18, fontSize: 14, marginBottom: 14, color: 'var(--text-muted)' }}>
            <span>Count: <strong>{data.count}</strong></span>
            <span>Income: <strong style={{ color: '#34d399' }}>{formatMoney(data.filteredIncome)}</strong></span>
            <span>Expenses: <strong style={{ color: '#f87171' }}>{formatMoney(data.filteredExpenses)}</strong></span>
          </div>
        )}

        <div className="table-wrap">
          <table>
            <thead>
              <tr><th>Date</th><th>Type</th><th>Category</th><th>Method</th><th>Description</th><th>Amount</th><th>Actions</th></tr>
            </thead>
            <tbody>
              {data?.items.map(t => (
                <tr key={t.id}>
                  <td>{t.date}</td>
                  <td><span className={`badge ${t.type === 'INCOME' ? 'badge-green' : 'badge-red'}`}>{t.typeLabel}</span></td>
                  <td>{t.category}</td>
                  <td>{t.paymentMethod}</td>
                  <td>{t.description}</td>
                  <td style={{ fontWeight: 600 }}>{formatMoney(t.amount)}</td>
                  <td style={{ display: 'flex', gap: 8 }}>
                    <button className="btn btn-ghost" onClick={() => startEdit(t)}>Edit</button>
                    <button className="btn btn-danger" onClick={() => void handleDelete(t.id)}>Delete</button>
                  </td>
                </tr>
              ))}
              {data?.items.length === 0 && (
                <tr><td colSpan={7} style={{ color: 'var(--text-muted)', textAlign: 'center' }}>No matching transactions.</td></tr>
              )}
            </tbody>
          </table>
        </div>
      </div>
    </>
  );
}
