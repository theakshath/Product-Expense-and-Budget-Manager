import { apiFetch } from '../api.js';
import { fmtMoney, showToast, openModal, closeModal } from '../app.js';
import { escapeHtml } from './dashboard.js';

export async function renderGoals(container) {
  container.innerHTML = `
    <div class="glass-card" style="margin-bottom:16px;">
      <h3 style="font-size:15px;margin-bottom:12px;">Create Savings Goal</h3>
      <form id="g-form" class="form-grid" style="align-items:end;">
        <div class="field"><label>Goal Name</label><input id="g-name" placeholder="e.g. Laptop" required /></div>
        <div class="field"><label>Target Amount</label><input type="number" step="0.01" min="0.01" id="g-target" required /></div>
        <div class="field"><label>Saved So Far</label><input type="number" step="0.01" min="0" id="g-current" value="0" /></div>
        <div class="field"><label>Target Date</label><input type="date" id="g-date" /></div>
        <div><button type="submit" class="btn btn-primary">+ Create Goal</button></div>
      </form>
    </div>
    <div class="two-col" id="g-cards"></div>
  `;

  const load = async () => {
    const goals = await apiFetch('/goals');
    const grid = document.getElementById('g-cards');
    if (!goals.length) {
      grid.innerHTML = '<div class="glass-card empty-state" style="grid-column:1/-1;">No savings goals yet. Create your first goal above.</div>';
      return;
    }
    grid.innerHTML = goals.map((g) => {
      const pct = Number(g.percentage);
      return `
        <div class="glass-card tilt-card">
          <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;">
            <strong style="font-size:16px;">${escapeHtml(g.name)}</strong>
            <span class="badge badge-gold">${g.targetDate ? `Target: ${g.targetDate}` : 'Flexible'}</span>
          </div>
          <div style="font-size:13px;font-weight:700;color:var(--emerald);margin-bottom:6px;">${pct.toFixed(1)}% completed</div>
          <div class="progress-track" style="margin-bottom:12px;">
            <div class="progress-fill" style="width:${Math.min(100, pct)}%;background:#20A477;"></div>
          </div>
          <div style="display:grid;grid-template-columns:repeat(3,1fr);gap:8px;font-size:12px;margin-bottom:12px;">
            <div><span style="color:var(--text-secondary);">Target</span><br/><b>${fmtMoney(g.targetAmount)}</b></div>
            <div><span style="color:var(--text-secondary);">Saved</span><br/><b style="color:#20A477;">${fmtMoney(g.currentAmount)}</b></div>
            <div><span style="color:var(--text-secondary);">Remaining</span><br/><b>${fmtMoney(g.remainingAmount)}</b></div>
          </div>
          <div style="display:flex;justify-content:flex-end;gap:8px;">
            <button class="btn btn-primary" data-gcontrib="${g.id}" data-gname="${escapeHtml(g.name)}" style="padding:6px 12px;font-size:12px;">+ Contribute</button>
            <button class="btn btn-danger" data-gdel="${g.id}" style="padding:6px 12px;font-size:12px;">Delete</button>
          </div>
        </div>
      `;
    }).join('');

    grid.querySelectorAll('[data-gcontrib]').forEach((btn) => {
      btn.addEventListener('click', () => {
        openModal(`Contribute to ${btn.dataset.gname}`, `
          <form id="contrib-form">
            <div class="field" style="margin-bottom:14px;"><label>Contribution Amount</label>
              <input type="number" step="0.01" min="0.01" id="c-amt" required />
            </div>
            <button type="submit" class="btn btn-primary">Add Contribution</button>
          </form>
        `, () => {
          document.getElementById('contrib-form').addEventListener('submit', async (ev) => {
            ev.preventDefault();
            await apiFetch(`/goals/${btn.dataset.gcontrib}/contribute`, {
              method: 'POST',
              body: JSON.stringify({ amount: Number(document.getElementById('c-amt').value) })
            });
            closeModal();
            showToast('Contribution added!');
            await load();
          });
        });
      });
    });

    grid.querySelectorAll('[data-gdel]').forEach((btn) => {
      btn.addEventListener('click', async () => {
        if (!confirm('Delete this savings goal?')) return;
        await apiFetch(`/goals/${btn.dataset.gdel}`, { method: 'DELETE' });
        showToast('Savings goal deleted.');
        await load();
      });
    });
  };

  document.getElementById('g-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    try {
      await apiFetch('/goals', {
        method: 'POST',
        body: JSON.stringify({
          name: document.getElementById('g-name').value.trim(),
          targetAmount: Number(document.getElementById('g-target').value),
          currentAmount: Number(document.getElementById('g-current').value || 0),
          targetDate: document.getElementById('g-date').value || null
        })
      });
      e.target.reset();
      showToast('Savings goal created!');
      await load();
    } catch (err) {
      showToast(err.message, true);
    }
  });

  await load();
}

export async function renderRecurring(container) {
  const categories = await apiFetch('/categories');
  const today = new Date().toISOString().slice(0, 10);

  container.innerHTML = `
    <div class="glass-card" style="margin-bottom:16px;">
      <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:12px;">
        <h3 style="font-size:15px;">Schedule Recurring Transaction</h3>
        <button class="btn btn-champagne" id="r-process">Process Due Now</button>
      </div>
      <form id="r-form" class="form-grid" style="align-items:end;">
        <div class="field"><label>Type</label><select id="r-type"><option value="EXPENSE">Expense</option><option value="INCOME">Income</option></select></div>
        <div class="field"><label>Category</label><select id="r-cat">${categories.map((c) => `<option>${escapeHtml(c.name)}</option>`).join('')}</select></div>
        <div class="field"><label>Frequency</label><select id="r-freq"><option value="MONTHLY">Monthly</option><option value="WEEKLY">Weekly</option><option value="DAILY">Daily</option></select></div>
        <div class="field"><label>Amount</label><input type="number" step="0.01" min="0.01" id="r-amt" required /></div>
        <div class="field"><label>Description</label><input id="r-desc" required /></div>
        <div class="field"><label>Start Date</label><input type="date" id="r-start" value="${today}" required /></div>
        <div class="field"><label>End Date (Opt)</label><input type="date" id="r-end" /></div>
        <div><button type="submit" class="btn btn-primary">+ Schedule</button></div>
      </form>
    </div>
    <div class="glass-card" id="r-table-card"></div>
  `;

  const load = async () => {
    const items = await apiFetch('/recurring');
    const card = document.getElementById('r-table-card');
    if (!items.length) {
      card.innerHTML = '<div class="empty-state">No recurring transactions scheduled yet.</div>';
      return;
    }
    card.innerHTML = `<div class="table-wrap"><table>
      <thead><tr><th>Description</th><th>Type</th><th>Category</th><th>Frequency</th><th>Amount</th><th>Start</th><th>Last Generated</th><th>Status</th><th>Actions</th></tr></thead>
      <tbody>${items.map((r) => `
        <tr>
          <td>${escapeHtml(r.description)}</td>
          <td><span class="badge ${r.type === 'INCOME' ? 'badge-ok' : 'badge-bad'}">${r.typeLabel}</span></td>
          <td>${escapeHtml(r.category)}</td>
          <td>${r.frequencyLabel}</td>
          <td><b>${fmtMoney(r.amount)}</b></td>
          <td>${r.startDate}</td>
          <td>${r.lastGeneratedDate || 'Never'}</td>
          <td><span class="badge ${r.active ? 'badge-ok' : 'badge-warn'}">${r.active ? 'Active' : 'Inactive'}</span></td>
          <td style="display:flex;gap:6px;">
            <button class="btn btn-ghost" data-rtog="${r.id}" style="padding:5px 10px;font-size:11px;">Toggle</button>
            <button class="btn btn-danger" data-rdel="${r.id}" style="padding:5px 10px;font-size:11px;">Delete</button>
          </td>
        </tr>`).join('')}
      </tbody>
    </table></div>`;

    card.querySelectorAll('[data-rtog]').forEach((b) => b.addEventListener('click', async () => {
      await apiFetch(`/recurring/${b.dataset.rtog}/toggle`, { method: 'PATCH' });
      await load();
    }));
    card.querySelectorAll('[data-rdel]').forEach((b) => b.addEventListener('click', async () => {
      if (!confirm('Delete this recurring schedule?')) return;
      await apiFetch(`/recurring/${b.dataset.rdel}`, { method: 'DELETE' });
      await load();
    }));
  };

  document.getElementById('r-process').addEventListener('click', async () => {
    const res = await apiFetch('/recurring/process', { method: 'POST' });
    showToast(`${res.generatedCount} due transaction(s) generated.`);
    await load();
  });

  document.getElementById('r-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    try {
      await apiFetch('/recurring', {
        method: 'POST',
        body: JSON.stringify({
          type: document.getElementById('r-type').value,
          category: document.getElementById('r-cat').value,
          frequency: document.getElementById('r-freq').value,
          amount: Number(document.getElementById('r-amt').value),
          description: document.getElementById('r-desc').value.trim(),
          startDate: document.getElementById('r-start').value,
          endDate: document.getElementById('r-end').value || null
        })
      });
      document.getElementById('r-amt').value = '';
      document.getElementById('r-desc').value = '';
      showToast('Recurring schedule saved!');
      await load();
    } catch (err) {
      showToast(err.message, true);
    }
  });

  await load();
}

export async function renderBills(container) {
  const categories = await apiFetch('/categories');
  const expCats = categories.filter((c) => c.type === 'EXPENSE' || c.type === 'BOTH');
  const dueDef = new Date(Date.now() + 5 * 86400000).toISOString().slice(0, 10);
  const remDef = new Date(Date.now() + 3 * 86400000).toISOString().slice(0, 10);

  container.innerHTML = `
    <div class="glass-card" style="margin-bottom:16px;">
      <h3 style="font-size:15px;margin-bottom:12px;">Add Bill Reminder</h3>
      <form id="bill-form" class="form-grid" style="align-items:end;">
        <div class="field"><label>Bill Title</label><input id="bl-title" required placeholder="e.g. Electricity" /></div>
        <div class="field"><label>Category</label><select id="bl-cat">${expCats.map((c) => `<option>${escapeHtml(c.name)}</option>`).join('')}</select></div>
        <div class="field"><label>Amount</label><input type="number" step="0.01" min="0.01" id="bl-amt" required /></div>
        <div class="field"><label>Due Date</label><input type="date" id="bl-due" value="${dueDef}" required /></div>
        <div class="field"><label>Reminder Date</label><input type="date" id="bl-rem" value="${remDef}" required /></div>
        <div><button type="submit" class="btn btn-primary">+ Add Bill</button></div>
      </form>
    </div>
    <div class="glass-card" id="bill-table-card"></div>
  `;

  const load = async () => {
    const bills = await apiFetch('/bills');
    const card = document.getElementById('bill-table-card');
    if (!bills.length) {
      card.innerHTML = '<div class="empty-state">No bill reminders yet. Add an upcoming bill above.</div>';
      return;
    }
    card.innerHTML = `<div class="table-wrap"><table>
      <thead><tr><th>Bill Title</th><th>Category</th><th>Amount</th><th>Due Date</th><th>Reminder</th><th>Status</th><th>Actions</th></tr></thead>
      <tbody>${bills.map((b) => `
        <tr>
          <td><b>${escapeHtml(b.title)}</b></td>
          <td>${escapeHtml(b.category)}</td>
          <td>${fmtMoney(b.amount)}</td>
          <td>${b.dueDate}</td>
          <td>${b.reminderDate}</td>
          <td><span class="badge ${b.paid ? 'badge-ok' : (b.overdue ? 'badge-bad' : 'badge-warn')}">${b.paid ? 'Paid' : (b.overdue ? 'Overdue' : 'Pending')}</span></td>
          <td style="display:flex;gap:6px;">
            ${!b.paid ? `<button class="btn btn-primary" data-bpay="${b.id}" style="padding:5px 10px;font-size:11px;">Mark Paid</button>` : ''}
            <button class="btn btn-danger" data-bdel="${b.id}" style="padding:5px 10px;font-size:11px;">Delete</button>
          </td>
        </tr>`).join('')}
      </tbody>
    </table></div>`;

    card.querySelectorAll('[data-bpay]').forEach((btn) => btn.addEventListener('click', async () => {
      await apiFetch(`/bills/${btn.dataset.bpay}/pay`, { method: 'PATCH' });
      showToast('Bill marked as paid.');
      await load();
    }));
    card.querySelectorAll('[data-bdel]').forEach((btn) => btn.addEventListener('click', async () => {
      if (!confirm('Delete this bill reminder?')) return;
      await apiFetch(`/bills/${btn.dataset.bdel}`, { method: 'DELETE' });
      await load();
    }));
  };

  document.getElementById('bill-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    try {
      await apiFetch('/bills', {
        method: 'POST',
        body: JSON.stringify({
          title: document.getElementById('bl-title').value.trim(),
          category: document.getElementById('bl-cat').value,
          amount: Number(document.getElementById('bl-amt').value),
          dueDate: document.getElementById('bl-due').value,
          reminderDate: document.getElementById('bl-rem').value
        })
      });
      document.getElementById('bl-title').value = '';
      document.getElementById('bl-amt').value = '';
      showToast('Bill reminder added!');
      await load();
    } catch (err) {
      showToast(err.message, true);
    }
  });

  await load();
}
