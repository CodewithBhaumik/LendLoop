import { useCallback, useState } from 'react';
import { Link } from 'react-router-dom';
import { Camera, CircleAlert, CircleCheck, History, Keyboard, QrCode, Upload } from 'lucide-react';
import { api, get, post } from '../api.js';
import { date, dateTime, inr, label } from '../format.js';
import QrScanner from '../components/QrScanner.jsx';
import { Empty, ErrorBox, useLoad } from '../components/ui.jsx';

const PURPOSE_TEXT = { PICKUP: 'pickup', RETURN: 'return', HANDOFF: 'sale handoff' };

/**
 * The owner confirms a meeting by scanning the customer's QR code (or typing / uploading it).
 * Step 1 previews the deal without changing anything; step 2 confirms it.
 */
export default function Handoff() {
  const [mode, setMode] = useState('camera');
  const [typed, setTyped] = useState('');
  const [code, setCode] = useState(null);
  const [preview, setPreview] = useState(null);
  const [result, setResult] = useState(null);
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const recent = useLoad(() => get('/api/handoffs/recent'), [result]);

  const check = useCallback(async (text) => {
    setError(null);
    setPreview(null);
    setResult(null);
    setBusy(true);
    try {
      setPreview(await post('/api/handoffs/preview', { code: text }));
      setCode(text);
    } catch (e) {
      setError(e);
    } finally {
      setBusy(false);
    }
  }, []);

  const upload = async (e) => {
    const file = e.target.files[0];
    if (!file) return;
    const form = new FormData();
    form.append('image', file);
    setError(null);
    try {
      const res = await api('/api/handoffs/decode', { method: 'POST', form });
      check(res.text);
    } catch (err) {
      setError(err);
    }
    e.target.value = '';
  };

  const confirm = async () => {
    setBusy(true);
    setError(null);
    try {
      setResult(await post('/api/handoffs/verify', { code }));
      setPreview(null);
      setCode(null);
      setTyped('');
    } catch (e) {
      setError(e);
    } finally {
      setBusy(false);
    }
  };

  const reset = () => { setPreview(null); setResult(null); setError(null); setCode(null); };
  const scanning = !preview && !result;

  return (
    <>
      <div className="page-head">
        <div><h1>QR handoff</h1><p>Scan the code the other student shows to confirm a pickup, a return or a sale.</p></div>
      </div>
      <div className="split">
        <div className="stack lg">
          {scanning && (
            <div className="card pad stack">
              <div className="segmented">
                <button className={mode === 'camera' ? 'on' : ''} onClick={() => setMode('camera')}><Camera size={15} /> Camera</button>
                <button className={mode === 'type' ? 'on' : ''} onClick={() => setMode('type')}><Keyboard size={15} /> Type code</button>
                <button className={mode === 'upload' ? 'on' : ''} onClick={() => setMode('upload')}><Upload size={15} /> Upload photo</button>
              </div>
              <ErrorBox error={error} />
              {mode === 'camera' && <QrScanner onResult={check} />}
              {mode === 'type' && (
                <form className="row" onSubmit={(e) => { e.preventDefault(); check(typed); }}>
                  <input className="input code-text" style={{ flex: 1, fontSize: 18 }} placeholder="XXXX-XXXX-XXXX" value={typed}
                         onChange={(e) => setTyped(e.target.value.toUpperCase())} autoFocus />
                  <button className="btn primary" disabled={busy || typed.replace(/[^A-Z0-9]/g, '').length < 12}>Check</button>
                </form>
              )}
              {mode === 'upload' && (
                <label className="btn secondary" style={{ width: 'fit-content' }}>
                  <Upload size={16} /> Choose a photo or screenshot of the QR code
                  <input type="file" accept="image/*" hidden onChange={upload} />
                </label>
              )}
            </div>
          )}

          {preview && (
            <div className="card pad stack">
              <h2>Confirm {PURPOSE_TEXT[preview.purpose]}</h2>
              <dl className="kv">
                <dt>Item</dt><dd>{preview.itemTitle}</dd>
                <dt>{preview.purpose === 'HANDOFF' ? 'Buyer' : 'Customer'}</dt><dd>{preview.customerName}</dd>
                <dt>Deal</dt><dd>{preview.dealReference}</dd>
                {preview.startDate && <><dt>Dates</dt><dd>{date(preview.startDate)} - {date(preview.endDate)}</dd></>}
                {Number(preview.deposit) > 0 && <><dt>Deposit</dt><dd>{inr(preview.deposit)}</dd></>}
                {preview.lateDays > 0 && <><dt>Late by</dt><dd style={{ color: 'var(--danger-text)' }}>{preview.lateDays} day{preview.lateDays === 1 ? '' : 's'} &middot; late fee {inr(preview.lateFee)}</dd></>}
              </dl>
              {Number(preview.cashToCollect) > 0 && (
                <div className="banner warning">
                  <CircleAlert size={18} /> Not paid in the app yet: collect <strong>{inr(preview.cashToCollect)}</strong> in cash. It will be recorded when you confirm.
                </div>
              )}
              {preview.canVerify ? (
                <div className="row">
                  <button className="btn primary lg" disabled={busy} onClick={confirm}><CircleCheck size={18} /> Confirm {PURPOSE_TEXT[preview.purpose]}</button>
                  <button className="btn ghost" onClick={reset}>Scan another</button>
                </div>
              ) : (
                <>
                  <div className="banner danger"><CircleAlert size={18} /> {preview.problem}</div>
                  <button className="btn secondary" onClick={reset}>Scan another code</button>
                </>
              )}
              <ErrorBox error={error} />
            </div>
          )}

          {result && (
            <div className="card pad stack" style={{ textAlign: 'center', alignItems: 'center' }}>
              <div className="bubble-icon" style={{ background: 'var(--success-soft)', color: 'var(--success)', width: 64, height: 64, borderRadius: 20, display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
                <CircleCheck size={32} />
              </div>
              <h2>{label(PURPOSE_TEXT[result.purpose])} confirmed</h2>
              <p className="muted">{result.itemTitle}</p>
              {Number(result.cashCollected) > 0 && <p>Cash collected: <strong>{inr(result.cashCollected)}</strong></p>}
              {result.lateDays > 0 && <p className="small" style={{ color: 'var(--danger-text)' }}>Returned {result.lateDays} day(s) late. Late fee {inr(result.lateFee)} will come out of the deposit.</p>}
              <div className="row">
                <Link className="btn primary" to={result.saleId ? `/deals/sale/${result.saleId}` : `/deals/rental/${result.rentalId}`}>Open deal</Link>
                <button className="btn secondary" onClick={reset}>Scan another</button>
              </div>
            </div>
          )}
        </div>

        <div className="card">
          <div className="card-head"><h3 className="row"><History size={17} /> Recent handoffs</h3></div>
          <div className="card-body stack">
            {recent.data?.length ? recent.data.map((h, i) => (
              <div key={i} className="row between" style={{ flexWrap: 'nowrap' }}>
                <div><div className="strong small">{h.itemTitle}</div><div className="faint">{label(PURPOSE_TEXT[h.purpose])} &middot; {h.customerName}</div></div>
                <span className="faint" style={{ whiteSpace: 'nowrap' }}>{dateTime(h.verifiedAt)}</span>
              </div>
            )) : <Empty icon={QrCode} title="No handoffs yet" />}
          </div>
        </div>
      </div>
    </>
  );
}
