import { apiFetch, downloadEndpoint } from '../api.js';
import { AppState, fmtMoney, showToast, refreshSettings } from '../app.js';
import { renderCategoryDonut, renderIncomeExpenseBar } from '../charts.js';
import { escapeHtml } from './dashboard.js';

export async function renderReports(container) {
  const data = await apiFetch('/reports/summary');

  container.innerHTML = `
    <div class="glass-card" style="margin-bottom:16px;display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:12px;">
      <div>
        <strong style="font-size:16px;">Financial Reports &amp; Exports</strong>
        <p style="font-size:12px;color:var(--text-secondary);">Generated live from your local JSON ledger</p>
      </div>
      <div style="display:flex;gap:10px;">
        <button class="btn btn-primary" id="exp-csv">Export CSV Transactions</button>
        <button class="btn btn-champagne" id="exp-pdf">Export PDF Report</button>
      </div>
    </div>

    <div class="two-col" style="margin-bottom:16px;">
      <div class="glass-card" style="min-height:280px;display:flex;flex-direction:column;">
        <h3 style="font-size:15px;margin-bottom:10px;">Income vs Expense Comparison</h3>
        <div style="flex:1;position:relative;min-height:220px;"><canvas id="rep-bar"></canvas></div>
      </div>
      <div class="glass-card" style="min-height:280px;display:flex;flex-direction:column;">
        <h3 style="font-size:15px;margin-bottom:10px;">Category Expense Breakdown</h3>
        <div style="flex:1;position:relative;min-height:220px;"><canvas id="rep-donut"></canvas></div>
      </div>
    </div>

    <div class="two-col" style="margin-bottom:16px;">
      <div class="glass-card">
        <h3 style="font-size:15px;margin-bottom:10px;color:var(--champagne);">Financial Health Score: ${data.healthScore.score} / 100 (${escapeHtml(data.healthScore.rating)})</h3>
        ${(data.healthScore.factors || []).map((f) => `<p style="font-size:12px;color:var(--text-secondary);margin-bottom:5px;">&bull; ${escapeHtml(f)}</p>`).join('')}
      </div>
      <div class="glass-card">
        <h3 style="font-size:15px;margin-bottom:10px;">Rule-Based Insights</h3>
        ${(data.insights || []).map((i) => `<p style="font-size:12px;color:var(--text-secondary);margin-bottom:5px;">&bull; ${escapeHtml(i)}</p>`).join('')}
      </div>
    </div>

    <div class="secondary-grid">
      <div class="glass-card">
        <h3 style="font-size:14px;margin-bottom:8px;">Daily Spending</h3>
        ${data.daily.length ? `<div class="table-wrap"><table><tbody>${data.daily.slice(0, 8).map((d) => `<tr><td>${d.date}</td><td><b>${fmtMoney(d.amount)}</b></td></tr>`).join('')}</tbody></table></div>` : '<div class="empty-state">No daily data.</div>'}
      </div>
      <div class="glass-card">
        <h3 style="font-size:14px;margin-bottom:8px;">Weekly Spending</h3>
        ${data.weekly.length ? `<div class="table-wrap"><table><tbody>${data.weekly.slice(0, 8).map((w) => `<tr><td>${w.week}</td><td><b>${fmtMoney(w.amount)}</b></td></tr>`).join('')}</tbody></table></div>` : '<div class="empty-state">No weekly data.</div>'}
      </div>
      <div class="glass-card">
        <h3 style="font-size:14px;margin-bottom:8px;">Monthly Spending</h3>
        ${data.monthly.length ? `<div class="table-wrap"><table><tbody>${data.monthly.slice(0, 8).map((m) => `<tr><td>${m.month}</td><td><b>${fmtMoney(m.amount)}</b></td></tr>`).join('')}</tbody></table></div>` : '<div class="empty-state">No monthly data.</div>'}
      </div>
    </div>
  `;

  if (data.incomeVsExpense.length) renderIncomeExpenseBar('rep-bar', data.incomeVsExpense);
  if (data.categoryReport.length) renderCategoryDonut('rep-donut', data.categoryReport);

  document.getElementById('exp-csv').addEventListener('click', async () => {
    try {
      const saved = await downloadEndpoint('/reports/export/csv', 'transactions_export.csv');
      if (saved) showToast(`CSV saved to ${saved}`);
    } catch (err) { showToast(err.message, true); }
  });

  document.getElementById('exp-pdf').addEventListener('click', async () => {
    try {
      const saved = await downloadEndpoint('/reports/export/pdf', 'financial_report.pdf');
      if (saved) showToast(`PDF saved to ${saved}`);
    } catch (err) { showToast(err.message, true); }
  });
}

export async function renderCalendar(container) {
  let month = new Date().toISOString().slice(0, 7);
  let selectedDay = new Date().toISOString().slice(0, 10);

  container.innerHTML = `
    <div class="two-col" style="grid-template-columns:1.7fr 1fr;">
      <div class="glass-card">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:14px;">
          <button class="btn btn-ghost" id="cal-prev">&lsaquo; Prev</button>
          <strong id="cal-month" style="font-size:16px;">${month}</strong>
          <button class="btn btn-ghost" id="cal-next">Next &rsaquo;</button>
        </div>
        <div class="calendar-grid" style="margin-bottom:6px;text-align:center;font-size:11px;color:var(--text-secondary);font-weight:700;">
          <div>Mon</div><div>Tue</div><div>Wed</div><div>Thu</div><div>Fri</div><div>Sat</div><div>Sun</div>
        </div>
        <div class="calendar-grid" id="cal-grid"></div>
      </div>

      <div class="glass-card">
        <h3 id="cal-day-title" style="font-size:15px;margin-bottom:10px;">Transactions</h3>
        <div id="cal-day-list"></div>
      </div>
    </div>
  `;

  const shift = (d) => {
    const [y, m] = month.split('-').map(Number);
    const dt = new Date(y, m - 1 + d, 1);
    month = `${dt.getFullYear()}-${String(dt.getMonth() + 1).padStart(2, '0')}`;
    load();
  };

  const load = async () => {
    document.getElementById('cal-month').textContent = month;
    const data = await apiFetch(`/calendar?month=${month}`);
    const grid = document.getElementById('cal-grid');
    const blanks = Math.max(0, (data.firstDayOfWeek || 1) - 1);

    let html = '<div></div>'.repeat(blanks);
    for (const d of data.days) {
      const inc = Number(d.income) > 0 ? `<div style="font-size:10px;color:#20A477;">+${fmtMoney(d.income)}</div>` : '';
      const exp = Number(d.expense) > 0 ? `<div style="font-size:10px;color:#EF5350;">-${fmtMoney(d.expense)}</div>` : '';
      html += `
        <div class="cal-cell ${d.date === selectedDay ? 'selected' : ''}" data-cdate="${d.date}">
          <div style="font-weight:700;font-size:12px;margin-bottom:4px;">${d.day}</div>
          ${inc}${exp}
        </div>
      `;
    }
    grid.innerHTML = html;

    const showDay = (dateStr) => {
      selectedDay = dateStr;
      document.getElementById('cal-day-title').textContent = `Transactions on ${dateStr}`;
      const found = data.days.find((x) => x.date === dateStr);
      const list = document.getElementById('cal-day-list');
      if (!found || !found.transactions.length) {
        list.innerHTML = '<div class="empty-state">No transactions on this date.</div>';
      } else {
        list.innerHTML = `<div class="table-wrap"><table>
          <tbody>${found.transactions.map((t) => `
            <tr>
              <td>${escapeHtml(t.description)}<br/><span style="font-size:11px;color:var(--text-secondary);">${escapeHtml(t.category)}</span></td>
              <td style="text-align:right;color:${t.type === 'INCOME' ? '#20A477' : '#EF5350'};"><b>${fmtMoney(t.amount)}</b></td>
            </tr>`).join('')}
          </tbody>
        </table></div>`;
      }
    };

    grid.querySelectorAll('[data-cdate]').forEach((cell) => {
      cell.addEventListener('click', () => {
        grid.querySelectorAll('.cal-cell').forEach((c) => c.classList.remove('selected'));
        cell.classList.add('selected');
        showDay(cell.dataset.cdate);
      });
    });

    showDay(selectedDay);
  };

  document.getElementById('cal-prev').addEventListener('click', () => shift(-1));
  document.getElementById('cal-next').addEventListener('click', () => shift(1));
  await load();
}

export async function renderCategories(container) {
  container.innerHTML = `
    <div class="glass-card" style="margin-bottom:16px;">
      <form id="cat-form" style="display:flex;gap:10px;align-items:end;flex-wrap:wrap;">
        <div class="field"><label>Category Name</label><input id="c-name" required /></div>
        <div class="field"><label>Type</label><select id="c-type"><option>EXPENSE</option><option>INCOME</option><option>BOTH</option></select></div>
        <div class="field"><label>Color</label><input type="color" id="c-color" value="#20A477" style="width:60px;height:38px;padding:3px;" /></div>
        <button type="submit" class="btn btn-primary">+ Add Category</button>
      </form>
    </div>
    <div class="glass-card" id="cat-table-card"></div>
  `;

  const load = async () => {
    const cats = await apiFetch('/categories');
    const card = document.getElementById('cat-table-card');
    card.innerHTML = `<div class="table-wrap"><table>
      <thead><tr><th>Name</th><th>Type</th><th>Color</th><th>Transactions</th><th>Budgets</th><th>Actions</th></tr></thead>
      <tbody>${cats.map((c) => `
        <tr>
          <td><b>${escapeHtml(c.name)}</b></td>
          <td>${c.type}</td>
          <td><span style="display:inline-block;width:14px;height:14px;border-radius:4px;background:${c.colorHex};vertical-align:middle;margin-right:6px;"></span>${c.colorHex}</td>
          <td>${c.transactionCount}</td>
          <td>${c.budgetCount}</td>
          <td><button class="btn btn-danger" data-cdel="${c.id}" style="padding:5px 10px;font-size:11px;">Delete</button></td>
        </tr>`).join('')}
      </tbody>
    </table></div>`;

    card.querySelectorAll('[data-cdel]').forEach((btn) => btn.addEventListener('click', async () => {
      try {
        await apiFetch(`/categories/${btn.dataset.cdel}`, { method: 'DELETE' });
        showToast('Category deleted.');
        await load();
      } catch (err) {
        showToast(err.message, true);
      }
    }));
  };

  document.getElementById('cat-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    try {
      await apiFetch('/categories', {
        method: 'POST',
        body: JSON.stringify({
          name: document.getElementById('c-name').value.trim(),
          type: document.getElementById('c-type').value,
          colorHex: document.getElementById('c-color').value
        })
      });
      document.getElementById('c-name').value = '';
      showToast('Category added!');
      await load();
    } catch (err) {
      showToast(err.message, true);
    }
  });

  await load();
}

export async function renderSettings(container) {
  const s = await apiFetch('/settings');
  const currencies = [
    ['INR', '₹', 'INR (₹) - Indian Rupee'],
    ['USD', '$', 'USD ($) - US Dollar'],
    ['EUR', '€', 'EUR (€) - Euro'],
    ['GBP', '£', 'GBP (£) - British Pound'],
    ['JPY', '¥', 'JPY (¥) - Japanese Yen']
  ];

  container.innerHTML = `
    <div style="max-width:560px;">
      <div class="glass-card">
        <h3 style="font-size:16px;margin-bottom:14px;">Display &amp; Preferences</h3>
        <form id="set-form" style="display:flex;flex-direction:column;gap:12px;">
          <div class="field"><label>Display Name</label><input id="s-user" value="${escapeHtml(s.userName || 'User')}" /></div>
          <div class="field"><label>Currency</label>
            <select id="s-curr">${currencies.map(([code, sym, lbl]) => `<option value="${code}|${sym}" ${code === s.currencyCode ? 'selected' : ''}>${lbl}</option>`).join('')}</select>
          </div>
          <div class="field"><label>Theme</label>
            <select id="s-theme"><option value="Dark" ${s.theme !== 'Light' ? 'selected' : ''}>Dark (Emerald &amp; Champagne)</option><option value="Light" ${s.theme === 'Light' ? 'selected' : ''}>Light</option></select>
          </div>
          <div class="field"><label>Date Format</label>
            <select id="s-date">${['yyyy-MM-dd', 'dd/MM/yyyy', 'MM/dd/yyyy', 'dd MMM yyyy'].map((f) => `<option ${f === s.dateFormat ? 'selected' : ''}>${f}</option>`).join('')}</select>
          </div>
          <div><button type="submit" class="btn btn-primary">Save Preferences</button></div>
        </form>
      </div>
    </div>
  `;

  document.getElementById('set-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    const [currencyCode, currencySymbol] = document.getElementById('s-curr').value.split('|');
    await apiFetch('/settings', {
      method: 'PUT',
      body: JSON.stringify({
        userName: document.getElementById('s-user').value.trim(),
        currencyCode,
        currencySymbol,
        theme: document.getElementById('s-theme').value,
        dateFormat: document.getElementById('s-date').value
      })
    });
    await refreshSettings();
    showToast('Settings saved!');
  });
}

export function renderAbout(container) {
  container.innerHTML = `
    <div class="glass-card" style="max-width:780px;">
      <h2 style="font-size:20px;margin-bottom:10px;color:var(--champagne);">Personal Expense and Budget Manager</h2>
      <p style="font-size:13px;color:var(--text-secondary);line-height:1.6;">
        Desktop financial management suite powered by a <b>Java 21 Spring Boot + Jackson</b> REST backend,
        <b>local JSON storage</b>, and an <b>Electron</b> frontend styled in Emerald &amp; Champagne with
        <b>Three.js</b>, <b>GSAP</b>, <b>Chart.js</b>, and <b>Lucide</b>.
      </p>
    </div>
  `;
}
