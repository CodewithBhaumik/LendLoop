// Formatting helpers: Indian rupees, dates and human-friendly labels.

const inrWhole = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR', maximumFractionDigits: 0 });
const inrPaise = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR', minimumFractionDigits: 2 });

/** ₹1,25,000 (Indian digit grouping); paise only when present. */
export function inr(value) {
  if (value === null || value === undefined || value === '') return '-';
  const n = Number(value);
  return Number.isInteger(n) ? inrWhole.format(n) : inrPaise.format(n);
}

const dateFmt = new Intl.DateTimeFormat('en-IN', { day: 'numeric', month: 'short', year: 'numeric' });
const shortFmt = new Intl.DateTimeFormat('en-IN', { day: 'numeric', month: 'short' });
const timeFmt = new Intl.DateTimeFormat('en-IN', { hour: 'numeric', minute: '2-digit' });

const parse = (v) => (v instanceof Date ? v : new Date(String(v).length === 10 ? `${v}T00:00:00` : v));

export const date = (v) => (v ? dateFmt.format(parse(v)) : '-');
export const shortDate = (v) => (v ? shortFmt.format(parse(v)) : '-');
export const dateTime = (v) => (v ? `${shortFmt.format(parse(v))}, ${timeFmt.format(parse(v))}` : '-');

export function range(start, end) {
  if (!start || !end) return '-';
  if (start === end) return shortDate(start);
  return `${shortDate(start)} - ${shortDate(end)}`;
}

/** "just now", "5 min ago", "3 h ago", "yesterday", "4 days ago" or a date. */
export function ago(v) {
  if (!v) return '';
  const diff = (Date.now() - parse(v).getTime()) / 1000;
  if (diff < 60) return 'just now';
  if (diff < 3600) return `${Math.floor(diff / 60)} min ago`;
  if (diff < 86400) return `${Math.floor(diff / 3600)} h ago`;
  const days = Math.floor(diff / 86400);
  if (days === 1) return 'yesterday';
  if (days < 7) return `${days} days ago`;
  return date(v);
}

function daysBetween(a, b) {
  return Math.round((parse(b) - parse(a)) / 86400000);
}

export function dueText(end) {
  const days = daysBetween(isoToday(), end);
  if (days < 0) return `Overdue by ${-days} day${days === -1 ? '' : 's'}`;
  if (days === 0) return 'Due today';
  if (days === 1) return 'Due tomorrow';
  return `${days} days left`;
}

export function isoToday(offset = 0) {
  const d = new Date();
  d.setDate(d.getDate() + offset);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

export const typeLabel = { FREE: 'Free', RENT: 'For rent', SALE: 'For sale' };
export const typeBadge = { FREE: 'FREE', RENT: 'FOR RENT', SALE: 'FOR SALE' };
/** Badge colour of each listing type. */
export const typeKind = { FREE: 'green', RENT: 'brand', SALE: 'dark' };
export const methodLabel = { SIMULATED_UPI: 'Simulated UPI', CASH: 'Cash at handoff', DEPOSIT_ADJUSTMENT: 'From deposit' };
export const conditionLabel = { NEW: 'New', LIKE_NEW: 'Like new', GOOD: 'Good', FAIR: 'Fair' };

/** Generic "SOME_ENUM" -> "Some enum". */
export function label(value) {
  if (!value) return '';
  const s = String(value).toLowerCase().replace(/_/g, ' ');
  return s.charAt(0).toUpperCase() + s.slice(1);
}

/** Badge colour for common statuses. */
export function tone(status) {
  switch (status) {
    case 'AVAILABLE': case 'ACTIVE': case 'PAID': case 'COMPLETED': case 'RETURNED': case 'VERIFIED': case 'TRUSTED':
    case 'ACCEPTED': case 'REFUNDED': case 'RESOLVED':
      return 'success';
    case 'PENDING': case 'AWAITING_PICKUP': case 'AWAITING_HANDOFF': case 'RESERVED': case 'HELD': case 'UNDER_REVIEW':
    case 'AWAITING_INFO': case 'OPEN': case 'PARTIALLY_REFUNDED': case 'FLAGGED': case 'ELEVATED':
      return 'warning';
    case 'OVERDUE': case 'SUSPENDED': case 'REMOVED': case 'REJECTED': case 'DISPUTED': case 'CANCELLED': case 'FORFEITED':
    case 'UNDER_INVESTIGATION': case 'CONFIRMED_VIOLATION': case 'HIGH': case 'EXPIRED':
      return 'danger';
    case 'SOLD': case 'COUNTERED': case 'LOW':
      return 'info';
    default:
      return '';
  }
}

/** Price line for a listing card: "₹1,500", "₹120/day", "Free". */
export function priceText(l) {
  if (l.type === 'SALE') return inr(l.salePrice);
  if (l.type === 'RENT') return `${inr(l.rentDaily)}/day`;
  return 'Free';
}

/** "1 review", "3 reviews". */
export function plural(n, word) {
  return `${n} ${word}${n === 1 ? '' : 's'}`;
}

export function initials(name) {
  if (!name) return '?';
  const parts = name.trim().split(/\s+/);
  return (parts[0][0] + (parts.length > 1 ? parts[parts.length - 1][0] : '')).toUpperCase();
}
