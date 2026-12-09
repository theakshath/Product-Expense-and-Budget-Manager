const activeCharts = new Map();

export function destroyCharts() {
  for (const ch of activeCharts.values()) {
    ch.destroy();
  }
  activeCharts.clear();
}

export function renderCategoryDonut(canvasId, categoryExpenses) {
  const canvas = document.getElementById(canvasId);
  if (!canvas || !window.Chart) return;
  if (activeCharts.has(canvasId)) activeCharts.get(canvasId).destroy();

  const labels = categoryExpenses.map((c) => c.category);
  const data = categoryExpenses.map((c) => Number(c.amount));
  const colors = categoryExpenses.map((c) => c.colorHex || '#20A477');

  const chart = new window.Chart(canvas, {
    type: 'doughnut',
    data: {
      labels,
      datasets: [{ data, backgroundColor: colors, borderColor: '#0B1713', borderWidth: 2 }]
    },
    options: {
      responsive: true,
      maintainAspectRatio: false,
      cutout: '66%',
      plugins: {
        legend: { position: 'right', labels: { color: '#F5F1E8', boxWidth: 12 } }
      }
    }
  });
  activeCharts.set(canvasId, chart);
}

export function renderIncomeExpenseBar(canvasId, monthlySeries) {
  const canvas = document.getElementById(canvasId);
  if (!canvas || !window.Chart) return;
  if (activeCharts.has(canvasId)) activeCharts.get(canvasId).destroy();

  const labels = monthlySeries.map((m) => m.month);
  const income = monthlySeries.map((m) => Number(m.income));
  const expense = monthlySeries.map((m) => Number(m.expense));

  const chart = new window.Chart(canvas, {
    type: 'bar',
    data: {
      labels,
      datasets: [
        { label: 'Income', data: income, backgroundColor: '#20A477', borderRadius: 6 },
        { label: 'Expense', data: expense, backgroundColor: '#EF5350', borderRadius: 6 }
      ]
    },
    options: {
      responsive: true,
      maintainAspectRatio: false,
      scales: {
        x: { ticks: { color: '#A6B9AC' }, grid: { color: 'rgba(41,70,56,0.3)' } },
        y: { ticks: { color: '#A6B9AC' }, grid: { color: 'rgba(41,70,56,0.35)' } }
      },
      plugins: {
        legend: { labels: { color: '#F5F1E8', boxWidth: 12 } }
      }
    }
  });
  activeCharts.set(canvasId, chart);
}
