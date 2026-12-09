import { apiFetch } from '../api.js';
import { AppState, fmtMoney, navigate } from '../app.js';
import { animateCounter } from '../motion3d.js';
import { renderCategoryDonut, renderIncomeExpenseBar } from '../charts.js';

export async function renderDashboard(container) {
  const data = await apiFetch('/dashboard');
  AppState.settings = data.settings || AppState.settings;

  const hs = data.healthScore || { score: 0, rating: 'No Data' };
  const goals = data.savingsGoals || [];
  const bills = data.upcomingBills || [];
  const budgets = data.budgetProgress || [];
  const recent = data.recentTransactions || [];

  container.innerHTML = `
    <div class="two-col" style="margin-bottom:16px;grid-template-columns:2.4fr 1fr;">
      <div class="glass-card tilt-card" style="display:flex;justify-content:space-between;align-items:center;gap:14px;">
        <div>
          <h2 style="font-size:20px;margin-bottom:4px;">Welcome Back, ${escapeHtml(AppState.settings.userName || 'User')}!</h2>
          <p style="font-size:12px;color:var(--text-secondary);">Overview for ${data.currentMonth}</p>
        </div>
        <div style="display:flex;gap:8px;flex-wrap:wrap;">
          <button class="btn btn-primary" id="dash-add-inc">+ Add Income</button>
          <button class="btn btn-danger" id="dash-add-exp">- Add Expense</button>
        </div>
      </div>

      <div class="glass-card tilt-card" style="border-color:rgba(214,183,121,0.45);">
        <div class="kpi-label"><span>Financial Health Score</span><span class="badge badge-gold">${escapeHtml(hs.rating)}</span></div>
        <div class="kpi-value champagne">${hs.score} / 100</div>
      </div>
    </div>

    <div class="kpi-grid">
      <div class="glass-card tilt-card">
        <div class="kpi-label"><span>Total Income</span></div>
        <div class="kpi-value emerald" id="kpi-inc"></div>
      </div>
      <div class="glass-card tilt-card">
        <div class="kpi-label"><span>Total Expenses</span></div>
        <div class="kpi-value danger" id="kpi-exp"></div>
      </div>
      <div class="glass-card tilt-card">
        <div class="kpi-label"><span>Available Balance</span></div>
        <div class="kpi-value" id="kpi-bal"></div>
      </div>
      <div class="glass-card tilt-card">
        <div class="kpi-label"><span>Monthly Budget</span></div>
        <div class="kpi-value champagne" id="kpi-bud"></div>
      </div>
    </div>

    <div class="secondary-grid">
      <div class="glass-card">
        <div class="kpi-label"><span>Budget Spent</span><span>${Number(data.budgetUsedPercentage || 0).toFixed(1)}%</span></div>
        <div style="font-size:16px;font-weight:700;margin:8px 0;">${fmtMoney(data.budgetSpent)} / ${fmtMoney(data.monthlyBudget)}</div>
        <div class="progress-track">
          <div class="progress-fill" style="width:${Math.min(100, Number(data.budgetUsedPercentage || 0))}%;background:${Number(data.budgetUsedPercentage) > 100 ? '#EF5350' : '#20A477'};"></div>
        </div>
        <div style="font-size:11px;color:var(--text-secondary);margin-top:6px;">Remaining: ${fmtMoney(data.remainingBudget)}</div>
      </div>

      <div class="glass-card">
        <div class="kpi-label"><span>Savings Rate</span></div>
        <div class="kpi-value emerald">${Number(data.savingsRate || 0).toFixed(1)}%</div>
        <div style="font-size:12px;color:var(--text-secondary);margin-top:4px;">Net Saved: ${fmtMoney(data.availableBalance)}</div>
      </div>

      <div class="glass-card">
        <div class="kpi-label"><span>Top Spending Category</span></div>
        <div class="kpi-value" style="font-size:20px;">${escapeHtml(data.topCategory || 'None')}</div>
        <div style="font-size:12px;color:var(--text-secondary);margin-top:4px;">Based on stored expenses</div>
      </div>
    </div>

    <div class="charts-grid">
      <div class="glass-card" style="min-height:280px;display:flex;flex-direction:column;">
        <h3 style="font-size:15px;margin-bottom:10px;">Expenses by Category</h3>
        <div style="flex:1;position:relative;min-height:210px;">
          ${data.categoryExpenses.length ? '<canvas id="dash-donut"></canvas>' : '<div class="empty-state">Your expense chart will appear after adding transactions.</div>'}
        </div>
      </div>

      <div class="glass-card" style="min-height:280px;display:flex;flex-direction:column;">
        <h3 style="font-size:15px;margin-bottom:10px;">Monthly Income vs Expenses</h3>
        <div style="flex:1;position:relative;min-height:210px;">
          ${data.monthlySeries.length ? '<canvas id="dash-bar"></canvas>' : '<div class="empty-state">Your monthly spending chart will appear after adding transactions.</div>'}
        </div>
      </div>

      <div style="display:flex;flex-direction:column;gap:14px;">
        <div class="glass-card">
          <h3 style="font-size:14px;margin-bottom:8px;color:var(--champagne);">Smart Insights</h3>
          ${(data.insights || []).slice(0, 3).map((i) => `<p style="font-size:12px;color:var(--text-secondary);margin-bottom:6px;">&bull; ${escapeHtml(i)}</p>`).join('')}
        </div>
        <div class="glass-card">
          <h3 style="font-size:14px;margin-bottom:6px;">Upcoming Bills</h3>
          ${bills.length ? `<p style="font-size:12px;">${bills.length} due soon: <b>${escapeHtml(bills[0].title)}</b> (${fmtMoney(bills[0].amount)})</p>` : '<p style="font-size:12px;color:var(--text-secondary);">No upcoming bills in the next 7 days.</p>'}
        </div>
        <div class="glass-card">
          <h3 style="font-size:14px;margin-bottom:6px;">Savings Goal</h3>
          ${goals.length ? `
            <p style="font-size:12px;margin-bottom:6px;"><b>${escapeHtml(goals[0].name)}</b>: ${fmtMoney(goals[0].currentAmount)} / ${fmtMoney(goals[0].targetAmount)}</p>
            <div class="progress-track"><div class="progress-fill" style="width:${Math.min(100, Number(goals[0].percentage))}%;background:#20A477;"></div></div>
          ` : '<p style="font-size:12px;color:var(--text-secondary);">No savings goals created yet.</p>'}
        </div>
      </div>
    </div>

    <div class="two-col">
      <div class="glass-card">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
          <h3 style="font-size:15px;">Recent Transactions</h3>
          <button class="btn btn-ghost" id="dash-view-tx" style="padding:6px 12px;font-size:12px;">View All &rarr;</button>
        </div>
        ${recent.length ? `
          <div class="table-wrap"><table>
            <thead><tr><th>Date</th><th>Category</th><th>Type</th><th>Amount</th><th>Description</th></tr></thead>
            <tbody>${recent.map((t) => `
              <tr>
                <td>${t.date}</td>
                <td>${escapeHtml(t.category)}</td>
                <td><span class="badge ${t.type === 'INCOME' ? 'badge-ok' : 'badge-bad'}">${t.typeLabel}</span></td>
                <td>${fmtMoney(t.amount)}</td>
                <td>${escapeHtml(t.description)}</td>
              </tr>`).join('')}
            </tbody>
          </table></div>
        ` : '<div class="empty-state">No transactions yet. Start by adding your first income or expense.</div>'}
      </div>

      <div class="glass-card">
        <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:10px;">
          <h3 style="font-size:15px;">Monthly Budget Progress</h3>
          <button class="btn btn-ghost" id="dash-view-bud" style="padding:6px 12px;font-size:12px;">Manage &rarr;</button>
        </div>
        ${budgets.length ? budgets.map((b) => `
          <div style="margin-bottom:12px;">
            <div style="display:flex;justify-content:space-between;font-size:12px;margin-bottom:4px;">
              <span><b>${escapeHtml(b.category)}</b> (${fmtMoney(b.spent)} / ${fmtMoney(b.limitAmount)})</span>
              <span>${Number(b.percentage).toFixed(1)}% &bull; ${escapeHtml(b.status)}</span>
            </div>
            <div class="progress-track">
              <div class="progress-fill" style="width:${Math.min(100, Number(b.percentage))}%;background:${statusColor(b.status)};"></div>
            </div>
          </div>`).join('') : '<div class="empty-state">No budgets created. Create your first budget to track spending.</div>'}
      </div>
    </div>
  `;

  animateCounter(document.getElementById('kpi-inc'), data.totalIncome, fmtMoney);
  animateCounter(document.getElementById('kpi-exp'), data.totalExpenses, fmtMoney);
  animateCounter(document.getElementById('kpi-bal'), data.availableBalance, fmtMoney);
  animateCounter(document.getElementById('kpi-bud'), data.monthlyBudget, fmtMoney);

  if (data.categoryExpenses.length) renderCategoryDonut('dash-donut', data.categoryExpenses);
  if (data.monthlySeries.length) renderIncomeExpenseBar('dash-bar', data.monthlySeries);

  document.getElementById('dash-add-inc').addEventListener('click', () => navigate('add-income'));
  document.getElementById('dash-add-exp').addEventListener('click', () => navigate('add-expense'));
  document.getElementById('dash-view-tx').addEventListener('click', () => navigate('transactions'));
  document.getElementById('dash-view-bud').addEventListener('click', () => navigate('budgets'));
}

function statusColor(status) {
  if (status === 'Exceeded') return '#EF5350';
  if (status === 'Near limit') return '#EA580C';
  if (status === 'Approaching limit') return '#F59E0B';
  return '#20A477';
}

export function escapeHtml(str) {
  return String(str ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
}
