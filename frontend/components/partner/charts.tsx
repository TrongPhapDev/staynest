"use client";

export function OccupancyChart({
  labels,
  mine,
  baseline,
}: {
  labels: string[];
  mine: (number | null)[];
  baseline: number | null;
}) {
  const width = 680;
  const height = 235;
  const padLeft = 44;
  const padRight = 18;
  const padTop = 14;
  const padBottom = 30;

  const chartW = width - padLeft - padRight;
  const chartH = height - padTop - padBottom;
  const n = Math.max(1, labels.length);
  const stepX = chartW / n;
  const barW = Math.max(8, Math.min(34, stepX * 0.52));

  const getY = (val: number) =>
    padTop + (1 - Math.min(Math.max(val, 0), 100) / 100) * chartH;
  const yTicks = [0, 20, 40, 60, 80, 100];
  const labelEvery = Math.max(1, Math.ceil(n / 10));

  const avgY = baseline != null ? getY(baseline) : null;
  const avgPoints =
    avgY != null
      ? labels.map((_, i) => `${padLeft + i * stepX + stepX / 2},${avgY}`).join(" ")
      : "";

  return (
    <div className="snp-chart-wrap">
      <svg
        viewBox={`0 0 ${width} ${height}`}
        className="snp-chart-svg"
        role="img"
        aria-label="Biểu đồ công suất phòng theo ngày"
      >
        {yTicks.map((tick) => {
          const y = getY(tick);
          return (
            <g key={tick}>
              <line x1={padLeft} y1={y} x2={width - padRight} y2={y} stroke="#e2e8f0" strokeWidth="1" />
              <text x={padLeft - 8} y={y + 4} textAnchor="end" fill="#94a3b8" fontSize="11">
                {tick}%
              </text>
            </g>
          );
        })}

        {mine.map((val, i) => {
          if (val == null) return null;
          const x = padLeft + i * stepX + (stepX - barW) / 2;
          const y = getY(val);
          const barHeight = Math.max(val > 0 ? 3 : 0, padTop + chartH - y);
          return (
            <rect
              key={labels[i] || i}
              x={x}
              y={padTop + chartH - barHeight}
              width={barW}
              height={barHeight}
              fill="#f5a623"
              rx={3}
            >
              <title>{`${labels[i]}: ${val}% công suất đã giữ`}</title>
            </rect>
          );
        })}

        {avgPoints && (
          <polyline
            fill="none"
            stroke="#7c6f9e"
            strokeWidth="2.2"
            points={avgPoints}
          />
        )}

        {avgY != null &&
          labels.map((lbl, i) => {
            if (n > 14 && i % 2 !== 0 && i !== n - 1) return null;
            const cx = padLeft + i * stepX + stepX / 2;
            return (
              <circle
                key={`dot-${lbl}-${i}`}
                cx={cx}
                cy={avgY}
                r={3.5}
                fill="#ffffff"
                stroke="#7c6f9e"
                strokeWidth="2"
              >
                <title>{`Trung bình kỳ: ${Math.round(baseline ?? 0)}%`}</title>
              </circle>
            );
          })}

        {labels.map((lbl, i) => {
          const isLast = i === n - 1;
          const prevTick = Math.floor((n - 2) / labelEvery) * labelEvery;
          if (i % labelEvery !== 0 && !(isLast && n - 1 - prevTick >= labelEvery)) return null;
          const x = padLeft + i * stepX + stepX / 2;
          return (
            <text
              key={`lbl-${lbl}-${i}`}
              x={x}
              y={height - 8}
              textAnchor="middle"
              fill="#64748b"
              fontSize="11"
            >
              {lbl}
            </text>
          );
        })}
      </svg>
    </div>
  );
}

export function DailyRevenueChart({
  labels,
  sales,
  bookings,
}: {
  labels: string[];
  sales: number[];
  bookings: number[];
}) {
  const width = 680;
  const height = 235;
  const padLeft = 58;
  const padRight = 18;
  const padTop = 14;
  const padBottom = 30;

  const chartW = width - padLeft - padRight;
  const chartH = height - padTop - padBottom;
  const n = Math.max(1, labels.length);
  const stepX = chartW / n;
  const barW = Math.max(6, Math.min(28, stepX * 0.65));

  const rawMax = Math.max(100000, ...sales);
  const yMax = Math.ceil(rawMax / 500000) * 500000;
  const yTicks = [0, 0.25, 0.5, 0.75, 1].map((r) => Math.round(yMax * r));
  const getY = (v: number) => padTop + (1 - Math.min(v, yMax) / yMax) * chartH;
  const labelEvery = Math.max(1, Math.ceil(n / 10));

  const formatTick = (v: number) => {
    if (v === 0) return "0";
    if (v >= 1_000_000) return `${(v / 1_000_000).toFixed(v % 1_000_000 === 0 ? 0 : 1)}tr`;
    return `${Math.round(v / 1000)}k`;
  };

  return (
    <div className="snp-chart-wrap">
      <svg
        viewBox={`0 0 ${width} ${height}`}
        className="snp-chart-svg"
        role="img"
        aria-label="Biểu đồ doanh thu theo ngày"
      >
        {yTicks.map((tick) => {
          const y = getY(tick);
          return (
            <g key={tick}>
              <line x1={padLeft} y1={y} x2={width - padRight} y2={y} stroke="#e2e8f0" strokeWidth="1" />
              <text x={padLeft - 8} y={y + 4} textAnchor="end" fill="#94a3b8" fontSize="11">
                {formatTick(tick)}
              </text>
            </g>
          );
        })}

        {sales.map((val, i) => {
          const x = padLeft + i * stepX + (stepX - barW) / 2;
          const h = val > 0 ? Math.max(4, (val / yMax) * chartH) : 0;
          return (
            <rect
              key={labels[i] || i}
              x={x}
              y={padTop + chartH - h}
              width={barW}
              height={h}
              fill="#2f9e6b"
              rx={3}
            >
              <title>{`${labels[i]}: ${val.toLocaleString("vi-VN")} ₫ (${bookings[i] ?? 0} đơn)`}</title>
            </rect>
          );
        })}

        {labels.map((lbl, i) => {
          const isLast = i === n - 1;
          const prevTick = Math.floor((n - 2) / labelEvery) * labelEvery;
          if (i % labelEvery !== 0 && !(isLast && n - 1 - prevTick >= labelEvery)) return null;
          const x = padLeft + i * stepX + stepX / 2;
          return (
            <text
              key={`rev-${lbl}-${i}`}
              x={x}
              y={height - 8}
              textAnchor="middle"
              fill="#64748b"
              fontSize="11"
            >
              {lbl}
            </text>
          );
        })}
      </svg>
    </div>
  );
}

export function ChartLegend({ items }: { items: { color: string; label: string }[] }) {
  return (
    <div className="snp-chart-legend">
      {items.map((item) => (
        <span key={item.label} className="snp-chart-legend-item">
          <i className="snp-chart-swatch" style={{ backgroundColor: item.color }} />
          <span>{item.label}</span>
        </span>
      ))}
    </div>
  );
}
