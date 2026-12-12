/**
 * LibraSphere Interactive Charts (Pure SVG/HTML5 Canvas - Zero External Dependencies)
 */
const Charts = (() => {
  function renderCirculationBarChart(container, series) {
    if (!container) return;
    if (!series || series.length === 0) {
      container.innerHTML = '<div class="empty-state"><p>No circulation activity in this period.</p></div>';
      return;
    }

    const maxVal = Math.max(4, ...series.flatMap(d => [d.issuedCount, d.returnedCount]));
    const width = 640;
    const height = 240;
    const padL = 36;
    const padR = 16;
    const padT = 18;
    const padB = 34;
    const chartW = width - padL - padR;
    const chartH = height - padT - padB;
    const groupW = chartW / series.length;
    const barW = Math.min(24, groupW * 0.3);

    const gridLines = [0, 0.25, 0.5, 0.75, 1].map(frac => {
      const y = padT + chartH * (1 - frac);
      const val = Math.round(maxVal * frac);
      return `
        <line x1="${padL}" y1="${y}" x2="${width - padR}" y2="${y}" stroke="var(--border-color)" stroke-dasharray="3 3" />
        <text x="${padL - 8}" y="${y + 4}" text-anchor="end" font-size="11" fill="var(--text-muted)">${val}</text>
      `;
    }).join('');

    const bars = series.map((d, i) => {
      const cx = padL + groupW * i + groupW / 2;
      const h1 = (d.issuedCount / maxVal) * chartH;
      const h2 = (d.returnedCount / maxVal) * chartH;
      const y1 = padT + chartH - h1;
      const y2 = padT + chartH - h2;
      return `
        <g>
          <rect x="${cx - barW - 3}" y="${y1}" width="${barW}" height="${Math.max(2, h1)}" rx="5" fill="#2563eb">
            <title>${d.month}: ${d.issuedCount} Issued</title>
          </rect>
          <rect x="${cx + 3}" y="${y2}" width="${barW}" height="${Math.max(2, h2)}" rx="5" fill="#059669">
            <title>${d.month}: ${d.returnedCount} Returned</title>
          </rect>
          <text x="${cx}" y="${height - 10}" text-anchor="middle" font-size="11" fill="var(--text-muted)">${d.month}</text>
        </g>
      `;
    }).join('');

    container.innerHTML = `
      <svg viewBox="0 0 ${width} ${height}" style="width:100%;height:auto;display:block">
        ${gridLines}
        ${bars}
      </svg>
      <div class="chart-legend">
        <span><span class="legend-dot" style="background:#2563eb"></span>Issued Books</span>
        <span><span class="legend-dot" style="background:#059669"></span>Returned Books</span>
      </div>
    `;
  }

  function renderCategoryBreakdown(container, categories) {
    if (!container) return;
    if (!categories || categories.length === 0) {
      container.innerHTML = '<div class="empty-state"><p>No category borrow data available.</p></div>';
      return;
    }

    const total = categories.reduce((acc, c) => acc + c.borrowCount, 0);
    const maxCount = Math.max(1, ...categories.map(c => c.borrowCount));

    container.innerHTML = `
      <div style="display:flex;flex-direction:column;gap:14px">
        ${categories.map(cat => {
          const pct = total > 0 ? Math.round((cat.borrowCount / total) * 100) : 0;
          const barPct = Math.round((cat.borrowCount / maxCount) * 100);
          const color = cat.colorCode || '#2563eb';
          return `
            <div>
              <div style="display:flex;justify-content:space-between;font-size:13px;margin-bottom:5px">
                <span style="font-weight:600">${UI.escapeHtml(cat.name)}</span>
                <span style="color:var(--text-muted)">${cat.borrowCount} loans (${pct}%)</span>
              </div>
              <div style="height:9px;background:var(--bg-subtle);border-radius:999px;overflow:hidden;border:1px solid var(--border-color)">
                <div style="height:100%;width:${barPct}%;background:${UI.escapeHtml(color)};border-radius:999px;transition:width 0.4s ease"></div>
              </div>
            </div>
          `;
        }).join('')}
      </div>
    `;
  }

  return { renderCirculationBarChart, renderCategoryBreakdown };
})();
