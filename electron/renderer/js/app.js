import { initApiBase, apiFetch } from './api.js';
import { initBackground3D, destroyBackground3D, animateViewEntrance, attachCardTilt } from './motion3d.js';
import { destroyCharts } from './charts.js';
import { renderDashboard } from './modules/dashboard.js';
import { renderAddTransaction, renderTransactions } from './modules/transactions.js';
import { renderBudgets } from './modules/budgets.js';
import { renderGoals, renderRecurring, renderBills } from './modules/planning.js';
import { renderReports, renderCalendar, renderCategories, renderSettings, renderAbout } from './modules/analyticsAndSystem.js';

const META = {
  'dashboard': ['Dashboard', 'Real-time overview of your cashflow, budgets & financial health'],
  'add-income': ['Add Income', 'Record a new income entry to your local JSON ledger'],
  'add-expense': ['Add Expense', 'Record a new expense entry to your local JSON ledger'],
  'transactions': ['Transactions', 'Search, filter, sort, edit and delete your records'],
  'budgets': ['Manage Budgets', 'Set monthly category budgets and monitor utilization'],
  'goals': ['Savings Goals', 'Track target amounts and add goal contributions'],
  'recurring': ['Recurring Transactions', 'Automate daily, weekly and monthly transactions'],
  'bills': ['Bill Reminders', 'Track due dates, reminder dates and mark bills paid'],
  'reports': ['Reports & Analytics', 'Charts, summaries, financial insights & CSV/PDF exports'],
  'calendar': ['Calendar', 'Monthly calendar with daily income & expense totals'],
  'categories': ['Categories', 'Manage expense and income categories safely'],
  'settings': ['Settings', 'Theme, currency, date format, data backup & restore'],
  'about': ['About', 'Personal Expense and Budget Manager — Architecture & Stack']
};

export const AppState = {
  settings: { currencyCode: 'INR', currencySymbol: '₹', theme: 'Dark', dateFormat: 'yyyy-MM-dd', userName: 'User' },
  currentView: 'dashboard'
};

export function fmtMoney(val) {
  const sym = AppState.settings.currencySymbol || '₹';
  const num = Number(val) || 0;
  const sign = num < 0 ? '-' : '';
  return `${sign}${sym} ${Math.abs(num).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
}

export function showToast(msg, isError = false) {
  const el = document.getElementById('toast');
  el.textContent = msg;
  el.style.borderColor = isError ? '#EF5350' : '#D6B779';
  el.style.display = 'block';
  clearTimeout(el._timer);
  el._timer = setTimeout(() => { el.style.display = 'none'; }, 3200);
}

export function openModal(title, htmlContent, onMount) {
  const backdrop = document.getElementById('modal-backdrop');
  const card = document.getElementById('modal-card');
  document.getElementById('modal-title').textContent = title;
  document.getElementById('modal-body').innerHTML = htmlContent;
  backdrop.classList.add('open');
  if (window.gsap) {
    window.gsap.fromTo(card, { opacity: 0, scale: 0.94, y: 12 }, { opacity: 1, scale: 1, y: 0, duration: 0.22 });
  }
  if (onMount) onMount();
}

export function closeModal() {
  document.getElementById('modal-backdrop').classList.remove('open');
}

export async function refreshSettings() {
  try {
    AppState.settings = await apiFetch('/settings');
    document.body.classList.toggle('theme-light', AppState.settings.theme === 'Light');
  } catch (_) {
  }
}

export async function navigate(view) {
  AppState.currentView = view;
  document.querySelectorAll('.nav-item').forEach((btn) => {
    btn.classList.toggle('active', btn.dataset.view === view);
  });

  const [title, sub] = META[view] || ['Dashboard', ''];
  document.getElementById('page-title').textContent = title;
  document.getElementById('page-subtitle').textContent = sub;

  const container = document.getElementById('view-container');
  destroyCharts();
  container.innerHTML = '<div class="glass-card empty-state">Loading...</div>';

  try {
    switch (view) {
      case 'dashboard': await renderDashboard(container); break;
      case 'add-income': await renderAddTransaction(container, 'INCOME'); break;
      case 'add-expense': await renderAddTransaction(container, 'EXPENSE'); break;
      case 'transactions': await renderTransactions(container); break;
      case 'budgets': await renderBudgets(container); break;
      case 'goals': await renderGoals(container); break;
      case 'recurring': await renderRecurring(container); break;
      case 'bills': await renderBills(container); break;
      case 'reports': await renderReports(container); break;
      case 'calendar': await renderCalendar(container); break;
      case 'categories': await renderCategories(container); break;
      case 'settings': await renderSettings(container); break;
      case 'about': renderAbout(container); break;
    }
    animateViewEntrance(container);
    attachCardTilt(container);
    if (window.lucide) window.lucide.createIcons();
  } catch (err) {
    container.innerHTML = `<div class="glass-card empty-state" style="color:#FCA5A5;">Error loading view: ${err.message}</div>`;
  }
}

window.addEventListener('DOMContentLoaded', async () => {
  if (window.lucide) window.lucide.createIcons();
  document.getElementById('topbar-date').textContent = `Today: ${new Date().toISOString().slice(0, 10)}`;
  document.getElementById('modal-close').addEventListener('click', closeModal);
  document.getElementById('modal-backdrop').addEventListener('click', (e) => {
    if (e.target.id === 'modal-backdrop') closeModal();
  });

  document.getElementById('nav-list').addEventListener('click', (e) => {
    const btn = e.target.closest('.nav-item');
    if (btn && btn.dataset.view) navigate(btn.dataset.view);
  });

  await initApiBase();
  initBackground3D();
  await refreshSettings();
  await navigate('dashboard');
});

window.addEventListener('beforeunload', () => {
  destroyCharts();
  destroyBackground3D();
});
