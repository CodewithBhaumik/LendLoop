import { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  BadgeCheck, BedDouble, Bike, BookOpen, CircleAlert, FlaskConical, Guitar, Laptop, Package, Palette, Shirt, Star,
  Volleyball, Wrench, X,
} from 'lucide-react';
import { initials, label, tone } from '../format.js';

/* Small building blocks shared by every page. */

const CATEGORY_ICONS = {
  laptop: Laptop, 'book-open': BookOpen, 'flask-conical': FlaskConical, volleyball: Volleyball, wrench: Wrench,
  'bed-double': BedDouble, bike: Bike, guitar: Guitar, shirt: Shirt, palette: Palette,
};

function CategoryIcon({ icon, size = 18, ...rest }) {
  const Icon = CATEGORY_ICONS[icon] || Package;
  return <Icon size={size} {...rest} />;
}

/** The listing photo, or a soft tile with the category icon when there is no photo. */
export function ListingImage({ url, category, size = 34 }) {
  const [failed, setFailed] = useState(false);
  if (url && !failed) return <img src={url} alt="" loading="lazy" onError={() => setFailed(true)} />;
  const color = category?.color || '#6366F1';
  return (
    <div className="icon-tile" style={{ background: `linear-gradient(135deg, ${color}22, ${color}55)` }}>
      <span><CategoryIcon icon={category?.icon} size={size} color={color} /></span>
    </div>
  );
}

export function Avatar({ name, url, size = 32 }) {
  return (
    <span className="avatar" style={{ width: size, height: size, fontSize: size * 0.38 }}>
      {url ? <img src={url} alt="" /> : initials(name)}
    </span>
  );
}

export function Verified({ size = 15 }) {
  return <span className="verified" title="Verified student"><BadgeCheck size={size} /></span>;
}

export function Badge({ children, kind }) {
  return <span className={`badge ${kind || ''}`}>{children}</span>;
}

/** Coloured pill for an enum status such as AWAITING_PICKUP. */
export function Status({ value, text }) {
  return <Badge kind={tone(value)}>{text || label(value)}</Badge>;
}

export function Stars({ value, size = 14 }) {
  const full = Math.round(value || 0);
  return (
    <span className="stars">
      {[1, 2, 3, 4, 5].map((i) => <Star key={i} size={size} fill={i <= full ? 'currentColor' : 'none'} />)}
    </span>
  );
}

export function StarInput({ value, onChange }) {
  return (
    <span className="star-input">
      {[1, 2, 3, 4, 5].map((i) => (
        <button type="button" key={i} className={i <= value ? 'on' : ''} onClick={() => onChange(i)} aria-label={`${i} stars`}>
          <Star size={26} fill={i <= value ? 'currentColor' : 'none'} />
        </button>
      ))}
    </span>
  );
}

/** A number with its label, e.g. "Live listings 12". Links to `to` when given. */
export function StatTile({ icon: Icon, color, label, value, note, to }) {
  const body = (
    <div className="card stat">
      <div className="tile" style={{ background: `${color}18`, color }}><Icon size={20} /></div>
      <div>
        <div className="label">{label}</div>
        <div className="value">{value}</div>
        {note && <div className="faint">{note}</div>}
      </div>
    </div>
  );
  return to ? <Link to={to} className="tile-link">{body}</Link> : body;
}

export function Loading() {
  return <div className="loading"><div className="spinner" /></div>;
}

export function Empty({ icon: Icon = Package, title, children }) {
  return (
    <div className="empty">
      <div className="bubble-icon"><Icon size={28} /></div>
      <h3>{title}</h3>
      {children && <div className="muted" style={{ marginTop: 6 }}>{children}</div>}
    </div>
  );
}

export function ErrorBox({ error }) {
  if (!error) return null;
  return <div className="banner danger"><CircleAlert size={18} /> {error.message || String(error)}</div>;
}

export function Field({ label: text, hint, error, children }) {
  return (
    <div className="field">
      {text && <label>{text}</label>}
      {children}
      {error ? <span className="error">{error}</span> : hint && <span className="hint">{hint}</span>}
    </div>
  );
}

export function Modal({ title, onClose, children, footer, wide }) {
  useEffect(() => {
    const onKey = (e) => e.key === 'Escape' && onClose();
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [onClose]);
  return (
    <div className="modal-backdrop" onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
      <div className={`modal ${wide ? 'wide' : ''}`} role="dialog" aria-modal="true">
        <div className="modal-head">
          <h2>{title}</h2>
          <button className="icon-btn" onClick={onClose} aria-label="Close"><X size={18} /></button>
        </div>
        <div className="modal-body">{children}</div>
        {footer && <div className="modal-foot">{footer}</div>}
      </div>
    </div>
  );
}

/** A modal that asks for a written reason (admin decisions, cancellations). */
export function ReasonDialog({ title, description, confirm = 'Confirm', danger, minLength = 10, extra, onSubmit, onClose }) {
  const [reason, setReason] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const submit = async () => {
    setBusy(true);
    setError(null);
    try {
      await onSubmit(reason.trim());
      onClose();
    } catch (e) {
      setError(e);
    } finally {
      setBusy(false);
    }
  };
  return (
    <Modal title={title} onClose={onClose} footer={<>
      <button className="btn ghost" onClick={onClose}>Back</button>
      <button className={`btn ${danger ? 'danger' : 'primary'}`} disabled={busy || reason.trim().length < minLength} onClick={submit}>
        {confirm}
      </button>
    </>}>
      <div className="stack">
        {description && <p className="muted">{description}</p>}
        {extra}
        <ErrorBox error={error} />
        <Field label="Reason" hint={`At least ${minLength} characters. It is recorded.`}>
          <textarea className="input" value={reason} onChange={(e) => setReason(e.target.value)} autoFocus />
        </Field>
      </div>
    </Modal>
  );
}

/* ---------- toasts ---------- */

const ToastContext = createContext(() => {});

export function ToastProvider({ children }) {
  const [toasts, setToasts] = useState([]);
  const push = useCallback((message, kind = 'info') => {
    const id = Math.random();
    setToasts((t) => [...t, { id, message, kind }]);
    setTimeout(() => setToasts((t) => t.filter((x) => x.id !== id)), 4200);
  }, []);
  return (
    <ToastContext.Provider value={push}>
      {children}
      <div className="toast-host">
        {toasts.map((t) => <div key={t.id} className={`toast ${t.kind}`}>{t.message}</div>)}
      </div>
    </ToastContext.Provider>
  );
}

export const useToast = () => useContext(ToastContext);

/* ---------- data loading ---------- */

/** Runs an async loader and keeps {data, error, loading}; `reload()` runs it again. */
export function useLoad(loader, deps = []) {
  const [state, setState] = useState({ data: null, error: null, loading: true });
  const [tick, setTick] = useState(0);
  useEffect(() => {
    let alive = true;
    setState((s) => ({ ...s, loading: true }));
    loader()
      .then((data) => alive && setState({ data, error: null, loading: false }))
      .catch((error) => alive && setState({ data: null, error, loading: false }));
    return () => { alive = false; };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [...deps, tick]);
  return { ...state, reload: () => setTick((t) => t + 1) };
}

/** Wraps an action: shows a toast on success or error and returns its result. */
export function useAction() {
  const toast = useToast();
  const [busy, setBusy] = useState(false);
  const run = async (action, success) => {
    setBusy(true);
    try {
      const result = await action();
      if (success) toast(success);
      return result;
    } catch (e) {
      toast(e.message, 'error');
      return undefined;
    } finally {
      setBusy(false);
    }
  };
  return [run, busy];
}
