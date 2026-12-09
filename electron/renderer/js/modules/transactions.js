import { apiFetch } from '../api.js';
import { fmtMoney, showToast, openModal, closeModal, navigate } from '../app.js';
import { escapeHtml } from './dashboard.js';

export async function renderAddTransaction(container, defaultType) {
  const categories = await apiFetch('/categories');
  const today = new Date().toISOString().slice(0, 10);

  container.innerHTML = `
    <div class="glass-card" style="max-width:760px;">
      <h2 style="font-size:19px;margin-bottom:14px;">Record ${defaultType === 'INCOME' ? 'Income' : 'Expense'}</h2>
      <form id="tx-form">
        <div class="form-grid">
          <div class="field">
            <label>Date</label>
            <input type="date" id="tx-date" value="${today}" required />
          </div>
          <div class="field">
            <label>Type</label>
            <select id="tx-type">
              <option value="EXPENSE" ${defaultType === 'EXPENSE' ? 'selected' : ''}>Expense</option>
              <option value="INCOME" ${defaultType === 'INCOME' ? 'selected' : ''}>Income</option>
            </select>
          </div>
          <div class="field">
            <label>Category</label>
            <select id="tx-category"></select>
          </div>
          <div class="field">
            <label>Payment Method</label>
            <select id="tx-method">
              <option value="Cash">Cash</option>
              <option value="UPI">UPI</option>
              <option value="Card">Card</option>
              <option value="Bank Transfer">Bank Transfer</option>
              <option value="Net Banking">Net Banking</option>
            </select>
          </div>
          <div class="field">
            <label>Amount</label>
            <input type="number" step="0.01" min="0.01" id="tx-amount" placeholder="0.00" required />
          </div>
        </div>
        <div class="field" style="margin-top:12px;">
          <label>Description</label>
          <input type="text" id="tx-desc" placeholder="Enter transaction description" required />
        </div>
        <div style="display:flex;gap:10px;justify-content:flex-end;margin-top:18px;">
          <button type="reset" class="btn btn-ghost">Reset</button>
          <button type="submit" class="btn btn-primary">Save Transaction</button>
        </div>
      </form>
    </div>
  `;

  const typeSelect = document.getElementById('tx-type');
  const catSelect = document.getElementById('tx-category');

  const populateCats = () => {
    const t = typeSelect.value;
    const filtered = categories.filter((c) => c.type === 'BOTH' || c.type === t);
    catSelect.innerHTML = filtered.map((c) => `<option value="${escapeHtml(c.name)}">${escapeHtml(c.name)}</option>`).join('');
  };
  populateCats();
  typeSelect.addEventListener('change', populateCats);

  document.getElementById('tx-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    try {
      await apiFetch('/transactions', {
        method: 'POST',
        body: JSON.stringify({
          date: document.getElementById('tx-date').value,
          type: typeSelect.value,
          category: catSelect.value,
          paymentMethod: document.getElementById('tx-method').value,
          amount: Number(document.getElementById('tx-amount').value),
          description: document.getElementById('tx-desc').value.trim()
        })
      });
      showToast('Transaction saved permanently to JSON!');
      navigate('transactions');
    } catch (err) {
      showToast(err.message, true);
    }
  });
}

export async function renderTransactions(container) {
  const categories = await apiFetch('/categories');
  container.innerHTML = `
    <div class="glass-card" style="margin-bottom:16px;">
      <div class="form-grid">
        <div class="field"><label>Search</label><input id="f-query" placeholder="Description, category, date..." /></div>
        <div class="field"><label>Type</label>
          <select id="f-type"><option>All</option><option>Income</option><option>Expense</option></select>
        </div>
        <div class="field"><label>Category</label>
          <select id="f-cat"><option>All</option>${categories.map((c) => `<option>${escapeHtml(c.name)}</option>`).join('')}</select>
        </div>
        <div class="field"><label>From</label><input type="date" id="f-from" /></div>
        <div class="field"><label>To</label><input type="date" id="f-to" /></div>
        <div class="field"><label>Sort</label>
          <select id="f-sort">
            <option>Date (Newest)</option><option>Date (Oldest)</option>
            <option>Amount (High-Low)</option><option>Amount (Low-High)</option>
          </select>
        </div>
      </div>
      <div style="display:flex;justify-content:space-between;align-items:center;margin-top:14px;flex-wrap:wrap;gap:10px;">
        <div id="tx-summary-pills" style="display:flex;gap:10px;font-size:12px;"></div>
        <div style="display:flex;gap:8px;">
          <button class="btn btn-ghost" id="f-reset">Reset</button>
          <button class="btn btn-primary" id="f-apply">Apply Filters</button>
          <button class="btn btn-champagne" id="tx-new-btn">+ Add Expense</button>
        </div>
      </div>
    </div>

    <div class="glass-card" id="tx-table-card"></div>
  `;

  const loadList = async () => {
    const params = new URLSearchParams({
      query: document.getElementById('f-query').value,
      type: document.getElementById('f-type').value,
      category: document.getElementById('f-cat').value,
      from: document.getElementById('f-from').value,
      to: document.getElementById('f-to').value,
      sort: document.getElementById('f-sort').value
    });
    const res = await apiFetch(`/transactions?${params}`);
    document.getElementById('tx-summary-pills').innerHTML = `
      <span class="badge badge-gold">Count: ${res.count}</span>
      <span class="badge badge-ok">Income: ${fmtMoney(res.filteredIncome)}</span>
      <span class="badge badge-bad">Expenses: ${fmtMoney(res.filteredExpenses)}</span>
    `;

    const card = document.getElementById('tx-table-card');
    if (!res.items.length) {
      card.innerHTML = '<div class="empty-state">No transactions found. Add your first transaction to begin.</div>';
      return;
    }

    card.innerHTML = `<div class="table-wrap"><table>
      <thead><tr><th>Date</th><th>Description</th><th>Category</th><th>Method</th><th>Type</th><th>Amount</th><th>Actions</th></tr></thead>
      <tbody>${res.items.map((t) => `
        <tr>
          <td>${t.date}</td>
          <td>${escapeHtml(t.description)}</td>
          <td>${escapeHtml(t.category)}</td>
          <td>${escapeHtml(t.paymentMethod)}</td>
          <td><span class="badge ${t.type === 'INCOME' ? 'badge-ok' : 'badge-bad'}">${t.typeLabel}</span></td>
          <td><b>${fmtMoney(t.amount)}</b></td>
          <td style="display:flex;gap:6px;">
            <button class="btn btn-ghost" data-edit="${t.id}" style="padding:5px 10px;font-size:11px;">Edit</button>
            <button class="btn btn-danger" data-del="${t.id}" style="padding:5px 10px;font-size:11px;">Delete</button>
          </td>
        </tr>`).join('')}
      </tbody>
    </table></div>`;

    card.querySelectorAll('[data-del]').forEach((btn) => {
      btn.addEventListener('click', async () => {
        if (!confirm('Delete this transaction permanently?')) return;
        await apiFetch(`/transactions/${btn.dataset.del}`, { method: 'DELETE' });
        showToast('Transaction deleted.');
        await loadList();
      });
    });

    card.querySelectorAll('[data-edit]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const tx = res.items.find((x) => x.id === btn.dataset.edit);
        if (!tx) return;
        openModal('Edit Transaction', `
          <form id="edit-tx-form">
            <div class="field" style="margin-bottom:10px;"><label>Date</label><input type="date" id="e-date" value="${tx.date}" required /></div>
            <div class="field" style="margin-bottom:10px;"><label>Type</label>
              <select id="e-type"><option value="EXPENSE" ${tx.type === 'EXPENSE' ? 'selected' : ''}>Expense</option><option value="INCOME" ${tx.type === 'INCOME' ? 'selected' : ''}>Income</option></select>
            </div>
            <div class="field" style="margin-bottom:10px;"><label>Category</label>
              <select id="e-cat">${categories.map((c) => `<option ${c.name === tx.category ? 'selected' : ''}>${escapeHtml(c.name)}</option>`).join('')}</select>
            </div>
            <div class="field" style="margin-bottom:10px;"><label>Payment Method</label>
              <select id="e-method">${['Cash', 'UPI', 'Card', 'Bank Transfer', 'Net Banking'].map((m) => `<option ${m === tx.paymentMethod ? 'selected' : ''}>${m}</option>`).join('')}</select>
            </div>
            <div class="field" style="margin-bottom:10px;"><label>Amount</label><input type="number" step="0.01" min="0.01" id="e-amt" value="${tx.amount}" required /></div>
            <div class="field" style="margin-bottom:14px;"><label>Description</label><input type="text" id="e-desc" value="${escapeHtml(tx.description)}" required /></div>
            <div style="display:flex;justify-content:flex-end;gap:8px;">
              <button type="submit" class="btn btn-primary">Save Changes</button>
            </div>
          </form>
        `, () => {
          document.getElementById('edit-tx-form').addEventListener('submit', async (ev) => {
            ev.preventDefault();
            try {
              await apiFetch(`/transactions/${tx.id}`, {
                method: 'PUT',
                body: JSON.stringify({
                  date: document.getElementById('e-date').value,
                  type: document.getElementById('e-type').value,
                  category: document.getElementById('e-cat').value,
                  paymentMethod: document.getElementById('e-method').value,
                  amount: Number(document.getElementById('e-amt').value),
                  description: document.getElementById('e-desc').value.trim()
                })
              });
              closeModal();
              showToast('Transaction updated.');
              await loadList();
            } catch (err) {
              showToast(err.message, true);
            }
          });
        });
      });
    });
  };

  document.getElementById('f-apply').addEventListener('click', loadList);
  document.getElementById('f-reset').addEventListener('click', () => {
    document.getElementById('f-query').value = '';
    document.getElementById('f-type').value = 'All';
    document.getElementById('f-cat').value = 'All';
    document.getElementById('f-from').value = '';
    document.getElementById('f-to').value = '';
    loadList();
  });
  document.getElementById('tx-new-btn').addEventListener('click', () => navigate('add-expense'));
  await loadList();
}
