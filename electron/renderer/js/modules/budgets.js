import { apiFetch } from '../api.js';
import { fmtMoney, showToast, openModal, closeModal } from '../app.js';
import { escapeHtml } from './dashboard.js';

export async function renderBudgets(container) {
  const categories = await apiFetch('/categories');
  const expenseCats = categories.filter((c) => c.type === 'EXPENSE' || c.type === 'BOTH');
  let currentMonth = new Date().toISOString().slice(0, 7);

  container.innerHTML = `
    <div class="glass-card" style="margin-bottom:16px;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;">
      <div style="display:flex;align-items:center;gap:10px;">
        <button class="btn btn-ghost" id="b-prev">&lsaquo; Prev</button>
        <strong id="b-month-lbl" style="font-size:16px;">${currentMonth}</strong>
        <button class="btn btn-ghost" id="b-next">Next &rsaquo;</button>
      </div>
      <form id="b-form" style="display:flex;gap:10px;align-items:center;flex-wrap:wrap;">
        <select id="b-cat">${expenseCats.map((c) => `<option>${escapeHtml(c.name)}</option>`).join('')}</select>
        <input type="number" step="0.01" min="0.01" id="b-limit" placeholder="Monthly Limit" required style="width:150px;" />
        <button type="submit" class="btn btn-primary">Set / Update Budget</button>
      </form>
    </div>

    <div class="secondary-grid" id="b-summary"></div>
    <div class="two-col" id="b-cards"></div>
  `;

  const shiftMonth = (delta) => {
    const [y, m] = currentMonth.split('-').map(Number);
    const d = new Date(y, m - 1 + delta, 1);
    currentMonth = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`;
    loadBudgets();
  };

  const loadBudgets = async () => {
    document.getElementById('b-month-lbl').textContent = currentMonth;
    const data = await apiFetch(`/budgets?month=${currentMonth}`);

    document.getElementById('b-summary').innerHTML = `
      <div class="glass-card"><div class="kpi-label"><span>Total Monthly Budget</span></div><div class="kpi-value champagne">${fmtMoney(data.totalBudget)}</div></div>
      <div class="glass-card"><div class="kpi-label"><span>Total Spent</span></div><div class="kpi-value">${fmtMoney(data.totalSpent)}</div></div>
      <div class="glass-card"><div class="kpi-label"><span>Remaining Budget</span></div><div class="kpi-value ${Number(data.remainingBudget) < 0 ? 'danger' : 'emerald'}">${fmtMoney(data.remainingBudget)}</div></div>
    `;

    const grid = document.getElementById('b-cards');
    if (!data.items.length) {
      grid.innerHTML = '<div class="glass-card empty-state" style="grid-column:1/-1;">No budgets created for this month. Create your first budget above.</div>';
      return;
    }

    grid.innerHTML = data.items.map((b) => {
      const pct = Number(b.percentage);
      const badgeCls = b.status === 'Exceeded' ? 'badge-bad'
        : (b.status === 'Near limit' ? 'badge-near'
          : (b.status === 'Approaching limit' ? 'badge-warn' : 'badge-ok'));
      const barCol = b.status === 'Exceeded' ? '#EF5350'
        : (b.status === 'Near limit' ? '#EA580C'
          : (b.status === 'Approaching limit' ? '#F59E0B' : '#20A477'));
      return `
        <div class="glass-card tilt-card">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
            <strong style="font-size:16px;">${escapeHtml(b.category)}</strong>
            <span class="badge ${badgeCls}">${escapeHtml(b.status)}</span>
          </div>
          <div style="font-size:13px;font-weight:700;color:${barCol};margin-bottom:6px;">${pct.toFixed(1)}% utilized</div>
          <div class="progress-track" style="margin-bottom:12px;">
            <div class="progress-fill" style="width:${Math.min(100, pct)}%;background:${barCol};"></div>
          </div>
          <div style="display:grid;grid-template-columns:repeat(3,1fr);gap:8px;font-size:12px;margin-bottom:12px;">
            <div><span style="color:var(--text-secondary);">Budget</span><br/><b>${fmtMoney(b.limitAmount)}</b></div>
            <div><span style="color:var(--text-secondary);">Spent</span><br/><b>${fmtMoney(b.spent)}</b></div>
            <div><span style="color:var(--text-secondary);">Remaining</span><br/><b style="color:${Number(b.remaining) < 0 ? '#EF5350' : '#20A477'};">${fmtMoney(b.remaining)}</b></div>
          </div>
          <div style="display:flex;justify-content:flex-end;gap:8px;">
            <button class="btn btn-ghost" data-bedit="${b.id}" data-blim="${b.limitAmount}" data-bcat="${escapeHtml(b.category)}" style="padding:6px 12px;font-size:12px;">Edit</button>
            <button class="btn btn-danger" data-bdel="${b.id}" style="padding:6px 12px;font-size:12px;">Delete</button>
          </div>
        </div>
      `;
    }).join('');

    grid.querySelectorAll('[data-bdel]').forEach((btn) => {
      btn.addEventListener('click', async () => {
        if (!confirm('Delete this budget?')) return;
        await apiFetch(`/budgets/${btn.dataset.bdel}`, { method: 'DELETE' });
        showToast('Budget deleted.');
        await loadBudgets();
      });
    });

    grid.querySelectorAll('[data-bedit]').forEach((btn) => {
      btn.addEventListener('click', () => {
        openModal(`Edit Budget: ${btn.dataset.bcat}`, `
          <form id="edit-b-form">
            <div class="field" style="margin-bottom:14px;"><label>Monthly Limit</label>
              <input type="number" step="0.01" min="0.01" id="eb-limit" value="${btn.dataset.blim}" required />
            </div>
            <button type="submit" class="btn btn-primary">Save</button>
          </form>
        `, () => {
          document.getElementById('edit-b-form').addEventListener('submit', async (ev) => {
            ev.preventDefault();
            await apiFetch(`/budgets/${btn.dataset.bedit}`, {
              method: 'PUT',
              body: JSON.stringify({ limitAmount: Number(document.getElementById('eb-limit').value) })
            });
            closeModal();
            showToast('Budget updated.');
            await loadBudgets();
          });
        });
      });
    });
  };

  document.getElementById('b-prev').addEventListener('click', () => shiftMonth(-1));
  document.getElementById('b-next').addEventListener('click', () => shiftMonth(1));
  document.getElementById('b-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    try {
      await apiFetch('/budgets', {
        method: 'POST',
        body: JSON.stringify({
          category: document.getElementById('b-cat').value,
          month: currentMonth,
          limitAmount: Number(document.getElementById('b-limit').value)
        })
      });
      document.getElementById('b-limit').value = '';
      showToast('Budget saved!');
      await loadBudgets();
    } catch (err) {
      showToast(err.message, true);
    }
  });

  await loadBudgets();
}
