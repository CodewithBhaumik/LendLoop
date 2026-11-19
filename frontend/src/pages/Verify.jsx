import { useEffect, useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { Inbox, MailCheck, RefreshCw } from 'lucide-react';
import { get, post } from '../api.js';
import { useAuth } from '../auth.jsx';
import { dateTime } from '../format.js';
import { ErrorBox, useToast } from '../components/ui.jsx';
import AuthShell from './AuthShell.jsx';

/** Step 2 of registration: type the 6-digit code e-mailed to the college address. */
export default function Verify() {
  const { me, meta, setMe } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const toast = useToast();
  const [dispatch, setDispatch] = useState(location.state?.dispatch || null);
  const [code, setCode] = useState('');
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const [inbox, setInbox] = useState([]);
  const [cooldown, setCooldown] = useState(dispatch ? 60 : 0);

  const loadInbox = () => meta?.demoInbox && get('/api/auth/verification/inbox').then(setInbox).catch(() => {});

  useEffect(() => {
    if (me.verificationStatus === 'VERIFIED') navigate('/', { replace: true });
    loadInbox();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  useEffect(() => {
    if (cooldown <= 0) return undefined;
    const t = setTimeout(() => setCooldown(cooldown - 1), 1000);
    return () => clearTimeout(t);
  }, [cooldown]);

  const verify = async (e) => {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      setMe(await post('/api/auth/verification/verify', { code }));
      toast('Your college e-mail is verified. Welcome to LendLoop!');
      navigate('/');
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  };

  const resend = async () => {
    setError(null);
    try {
      setDispatch(await post('/api/auth/verification/send'));
      setCooldown(60);
      loadInbox();
      toast('A new code is on its way.');
    } catch (err) {
      setError(err);
    }
  };

  return (
    <AuthShell>
      <div className="empty" style={{ padding: '0 0 12px' }}>
        <div className="bubble-icon"><MailCheck size={30} /></div>
        <h1>Check your college e-mail</h1>
        <p className="muted" style={{ marginTop: 6 }}>
          We sent a 6-digit code to <strong>{dispatch?.maskedEmail || me.email}</strong>. It expires in a few minutes.
        </p>
      </div>
      <form className="stack" onSubmit={verify}>
        <ErrorBox error={error} />
        <input className="input otp" inputMode="numeric" maxLength={7} value={code} placeholder="000000"
               onChange={(e) => setCode(e.target.value.replace(/[^0-9 ]/g, ''))} autoFocus />
        <button className="btn primary lg block" disabled={busy || code.replace(/\s/g, '').length !== 6}>Verify e-mail</button>
        <div className="row between">
          <button type="button" className="btn ghost sm" onClick={resend} disabled={cooldown > 0}>
            <RefreshCw size={15} /> {cooldown > 0 ? `Resend in ${cooldown}s` : 'Send a new code'}
          </button>
          <Link to="/" className="btn ghost sm">Browse first</Link>
        </div>
      </form>

      {meta?.demoInbox && (
        <div className="card" style={{ marginTop: 24 }}>
          <div className="card-head">
            <div className="row"><Inbox size={18} /><strong>Demo inbox</strong></div>
            <button className="btn ghost sm" onClick={loadInbox}><RefreshCw size={14} /> Refresh</button>
          </div>
          <div className="card-body stack">
            <p className="faint">
              No e-mail server is configured, so messages are shown here instead of being sent. Configure SMTP for real delivery.
            </p>
            {inbox.length === 0 && <p className="muted">No messages yet.</p>}
            {inbox.slice(0, 3).map((m) => (
              <div key={m.id} className="card pad" style={{ boxShadow: 'none' }}>
                <div className="row between"><strong>{m.subject}</strong><span className="faint">{dateTime(m.createdAt)}</span></div>
                <pre style={{ whiteSpace: 'pre-wrap', fontFamily: 'inherit', margin: '8px 0 0' }}>{m.body}</pre>
              </div>
            ))}
          </div>
        </div>
      )}
    </AuthShell>
  );
}
