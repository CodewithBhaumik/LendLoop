import { useState } from 'react';
import { ChevronLeft, ChevronRight } from 'lucide-react';
import { isoToday } from '../format.js';

const DOW = ['Mo', 'Tu', 'We', 'Th', 'Fr', 'Sa', 'Su'];
const MONTH = new Intl.DateTimeFormat('en-IN', { month: 'long', year: 'numeric' });

const iso = (d) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;

/** Month view showing booked (red) and owner-blocked (struck through) days. */
export default function Calendar({ booked = [], blocked = [] }) {
  const [offset, setOffset] = useState(0);
  const first = new Date();
  first.setDate(1);
  first.setMonth(first.getMonth() + offset);
  const startPad = (first.getDay() + 6) % 7;
  const daysInMonth = new Date(first.getFullYear(), first.getMonth() + 1, 0).getDate();
  const today = isoToday();
  const inRanges = (day, ranges) => ranges.some((r) => day >= r.start && day <= r.end);

  const cells = [];
  for (let i = 0; i < startPad; i++) cells.push(<div key={`pad${i}`} />);
  for (let d = 1; d <= daysInMonth; d++) {
    const day = iso(new Date(first.getFullYear(), first.getMonth(), d));
    const cls = ['day'];
    if (inRanges(day, booked)) cls.push('booked');
    else if (inRanges(day, blocked)) cls.push('blocked');
    if (day === today) cls.push('today');
    if (day < today) cls.push('past');
    cells.push(<div key={day} className={cls.join(' ')}>{d}</div>);
  }

  return (
    <div>
      <div className="row between" style={{ marginBottom: 8 }}>
        <button className="icon-btn" onClick={() => setOffset(offset - 1)} disabled={offset <= 0} aria-label="Previous month"><ChevronLeft size={16} /></button>
        <strong>{MONTH.format(first)}</strong>
        <button className="icon-btn" onClick={() => setOffset(offset + 1)} disabled={offset >= 2} aria-label="Next month"><ChevronRight size={16} /></button>
      </div>
      <div className="calendar">
        {DOW.map((d) => <div key={d} className="dow">{d}</div>)}
        {cells}
      </div>
      <div className="row faint" style={{ marginTop: 8, gap: 14 }}>
        <span className="row" style={{ gap: 5 }}><span className="badge danger">&nbsp;</span> booked</span>
        <span className="row" style={{ gap: 5 }}><span className="badge">&nbsp;</span> blocked by owner</span>
      </div>
    </div>
  );
}
