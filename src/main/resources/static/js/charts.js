// Draws every <canvas data-chart>. The labels and values come from data attributes,
// and the same numbers are in a table under each chart.

const style = getComputedStyle(document.documentElement);
const colour = (name) => style.getPropertyValue(name).trim();

Chart.defaults.font.family = colour("--font");
Chart.defaults.font.size = 13;
Chart.defaults.color = colour("--text-secondary");
Chart.defaults.animation = false;

// A chart is a drawing, so it must wait until the fonts have arrived.
document.fonts.ready.then(() => Object.values(Chart.instances).forEach((chart) => chart.update()));

document.querySelectorAll("canvas[data-chart]").forEach((canvas) => {
  const isLine = canvas.dataset.chart === "line";
  const primary = colour(isLine ? "--primary" : "--navy");
  new Chart(canvas, {
    type: canvas.dataset.chart,
    data: {
      labels: canvas.dataset.labels.split("|"),
      datasets: [{
        label: canvas.dataset.name,
        data: canvas.dataset.values.split("|").map(Number),
        backgroundColor: primary,
        borderColor: primary,
        borderWidth: isLine ? 2 : 0,
        pointRadius: 4,
        pointHoverRadius: 6,
        borderRadius: 4,
        maxBarThickness: 36,
      }],
    },
    options: {
      maintainAspectRatio: false,
      interaction: { mode: "index", intersect: false },
      plugins: { legend: { display: false }, tooltip: { displayColors: false } },
      scales: {
        x: { grid: { display: false } },
        y: {
          beginAtZero: true,
          max: isLine ? 100 : Number(canvas.dataset.max) || undefined,
          ticks: { precision: 0, maxTicksLimit: 6 },
          grid: { color: colour("--border") },
          border: { display: false },
        },
      },
    },
  });
});
