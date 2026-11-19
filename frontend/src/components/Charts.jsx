import { useState } from 'react';

/* Two small, dependency-free charts for the admin overview. One series each, so they use a
   single brand colour, no legend (the card title names the series) and a table view. */

/** Clean axis ticks (steps of 1, 2 or 5 x 10^n) from zero to just above `max`. */
function niceTicks(max, count = 4) {
  if (max <= 0) return [0, 1];
  const raw = max / count;
  const power = 10 ** Math.floor(Math.log10(raw));
  const step = [1, 2, 5, 10].map((m) => m * power).find((s) => s >= raw);
  const ticks = [];
  for (let t = 0; t <= Math.ceil(max / step) * step; t += step) ticks.push(t);
  return ticks;
}

/**
 * Vertical columns over time. `data` = [{ key, label, value }]; `unit` names the value
 * ("deals"). Hovering or focusing a column shows its exact value.
 */
export function ColumnChart({ data, unit, height = 160 }) {
  const [active, setActive] = useState(null);
  const [asTable, setAsTable] = useState(false);
  const ticks = niceTicks(Math.max(...data.map((d) => d.value), 0));
  const top = ticks[ticks.length - 1];
  const tip = active === null ? null : data[active];

  return (
    <div>
      <div className="row end" style={{ marginBottom: 6 }}>
        <button className="btn ghost sm" onClick={() => setAsTable(!asTable)}>{asTable ? 'Show chart' : 'Show table'}</button>
      </div>
      {asTable ? (
        <div className="table-wrap" style={{ maxHeight: height + 40, overflowY: 'auto' }}>
          <table className="table">
            <thead><tr><th>Day</th><th className="right">{unit}</th></tr></thead>
            <tbody>{data.map((d) => <tr key={d.key}><td>{d.label}</td><td className="right num">{d.value}</td></tr>)}</tbody>
          </table>
        </div>
      ) : (
        <div className="col-chart">
          <div className="col-axis" style={{ height }}>
            {ticks.map((t) => <span key={t} style={{ bottom: `${(t / top) * 100}%` }}>{t}</span>)}
          </div>
          <div className="col-area">
            <div className="col-plot" style={{ height }} onMouseLeave={() => setActive(null)}>
              {ticks.map((t) => <div key={t} className="col-grid" style={{ bottom: `${(t / top) * 100}%` }} />)}
              {data.map((d, i) => (
                <div key={d.key} className={`col-slot ${active === i ? 'on' : ''}`} tabIndex={0}
                     aria-label={`${d.label}: ${d.value} ${unit}`}
                     onMouseEnter={() => setActive(i)} onFocus={() => setActive(i)} onBlur={() => setActive(null)}>
                  {d.value > 0 && <div className="col-bar" style={{ height: `${(d.value / top) * 100}%` }} />}
                </div>
              ))}
              {tip && (
                <div className="chart-tip" style={{ left: `${((active + 0.5) / data.length) * 100}%` }}>
                  <strong>{tip.value} {unit}</strong>
                  <span>{tip.label}</span>
                </div>
              )}
            </div>
            <div className="col-labels">
              <span>{data[0]?.label}</span>
              <span>{data[data.length - 1]?.label}</span>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

/** Ranked horizontal bars with the value at the tip. `items` = [{ key, label, value, note }]. */
export function BarList({ items, unit }) {
  const max = Math.max(...items.map((i) => i.value), 1);
  return (
    <div className="bar-list">
      {items.map((i) => (
        <div key={i.key} className="bar-row" tabIndex={0} aria-label={`${i.label}: ${i.value} ${unit}${i.note ? `, ${i.note}` : ''}`}>
          <span className="bar-label">{i.label}</span>
          <span className="bar-track">
            {i.value > 0 && <span className="bar-fill" style={{ width: `calc((100% - 44px) * ${i.value / max})` }} />}
            <span className="bar-value">{i.value}</span>
          </span>
          {i.note && <span className="faint bar-note">{i.note}</span>}
        </div>
      ))}
    </div>
  );
}
