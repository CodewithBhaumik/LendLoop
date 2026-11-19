import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { CircleAlert, Gavel, History, Info, ShieldCheck } from 'lucide-react';
import { get, post } from '../../api.js';
import { date, dateTime, inr, label } from '../../format.js';
import { Avatar, ErrorBox, Field, Loading, Modal, ReasonDialog, Stars, Status, useLoad } from '../../components/ui.jsx';
import { CaseTable } from '../Cases.jsx';

/** The decisions an admin can record, in rising order of severity. */
const ACTIONS = [
  ['MARK_TRUSTED', 'Mark as trusted', 'Shows a trusted badge. Only for verified, active students.'],
  ['FLAG_ACCOUNT', 'Flag for monitoring', 'Keeps the account under watch. The student is not notified.'],
  ['OPEN_INVESTIGATION', 'Open an investigation', 'Marks the account as under investigation while you collect evidence.'],
  ['WARN', 'Send a warning', 'The student receives a warning notification with your reason.'],
  ['RESTRICT_LISTINGS', 'Restrict listings', 'Blocks new listings for 1 to 90 days and pauses the live ones.'],
  ['RESTRICT_TRADING', 'Restrict trading', 'Blocks making and accepting offers for 1 to 90 days.'],
  ['CONFIRM_VIOLATION', 'Confirm a violation', 'Only after an investigation was opened and the evidence shows a rule was broken.'],
  ['SUSPEND', 'Suspend account', 'Locks the account immediately. The student is notified with your reason.'],
  ['RESTORE', 'Restore account', 'Lifts suspension and restrictions and resets the standing to normal.'],
];

function ActionDialog({ userId, onClose, onDone }) {
  const [action, setAction] = useState('WARN');
  const [reason, setReason] = useState('');
  const [days, setDays] = useState(7);
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const needsDays = action === 'RESTRICT_LISTINGS' || action === 'RESTRICT_TRADING';
  const current = ACTIONS.find((a) => a[0] === action);

  const submit = async () => {
    setBusy(true);
    setError(null);
    try {
      await post(`/api/admin/trust/accounts/${userId}/actions`, { action, reason: reason.trim(), days: needsDays ? Number(days) : null });
      onDone();
      onClose();
    } catch (e) {
      setError(e);
    } finally {
      setBusy(false);
    }
  };

  return (
    <Modal title="Record a decision" onClose={onClose} footer={<>
      <button className="btn ghost" onClick={onClose}>Back</button>
      <button className={`btn ${['SUSPEND', 'CONFIRM_VIOLATION'].includes(action) ? 'danger' : 'primary'}`} disabled={busy || reason.trim().length < 10} onClick={submit}>
        {current[1]}
      </button>
    </>}>
      <div className="stack">
        <ErrorBox error={error} />
        <Field label="Decision" hint={current[2]}>
          <select className="input" value={action} onChange={(e) => setAction(e.target.value)}>
            {ACTIONS.map(([value, text]) => <option key={value} value={value}>{text}</option>)}
          </select>
        </Field>
        {needsDays && (
          <Field label="For how many days?" hint="1 to 90 days.">
            <input className="input" type="number" min="1" max="90" value={days} onChange={(e) => setDays(e.target.value)} />
          </Field>
        )}
        <Field label="Reason" hint="At least 10 characters. It is stored in the audit log; warnings and restrictions show it to the student.">
          <textarea className="input" rows={4} value={reason} onChange={(e) => setReason(e.target.value)} />
        </Field>
      </div>
    </Modal>
  );
}

/** Everything about one account in one place, so the admin decides on evidence rather than a score. */
export default function AccountReview() {
  const { userId } = useParams();
  const { data, loading, error, reload } = useLoad(() => get(`/api/admin/trust/accounts/${userId}`), [userId]);
  const [deciding, setDeciding] = useState(false);
  const [dismissing, setDismissing] = useState(null);
  if (loading) return <Loading />;
  if (error) return <ErrorBox error={error} />;
  const { risk, profile: p } = data;
  const openFlags = data.flags.filter((f) => f.status === 'OPEN');

  return (
    <>
      <div className="page-head">
        <div className="row" style={{ flexWrap: 'nowrap' }}>
          <Avatar name={p.name} url={risk.avatarUrl} size={56} />
          <div>
            <h1>{p.name}</h1>
            <p>{p.rollNumber} &middot; {p.department}{p.year && `, year ${p.year}`}{p.hostel && ` · ${p.hostel}`}</p>
          </div>
        </div>
        <div className="row">
          <Link className="btn secondary" to={`/users/${p.id}`}>Public profile</Link>
          <button className="btn primary" onClick={() => setDeciding(true)}><Gavel size={16} /> Record a decision</button>
        </div>
      </div>

      <div className="banner">
        <Info size={18} />
        <span>Priority <strong>{risk.priority.toLowerCase()}</strong> (score {risk.score}) only orders the review queue. It is not a finding against this student.</span>
      </div>
      {p.status === 'SUSPENDED' && <div className="banner danger"><CircleAlert size={18} /> This account is suspended.</div>}

      <div className="split">
        <div className="stack lg">
          <div className="card">
            <div className="card-head"><h3>Risk signals</h3><span className="faint">{openFlags.length} open</span></div>
            <div className="card-body stack">
              {data.flags.length === 0 && <p className="faint">No signals for this account.</p>}
              {data.flags.map((f) => (
                <div key={f.id} className="card pad" style={{ boxShadow: 'none', opacity: f.status === 'OPEN' ? 1 : 0.7 }}>
                  <div className="row between">
                    <div className="row"><Status value={f.severity} /><strong>{f.label}</strong></div>
                    <Status value={f.status} />
                  </div>
                  <p className="small" style={{ marginTop: 6 }}>{f.evidence}</p>
                  <div className="row between" style={{ marginTop: 6 }}>
                    <span className="faint">
                      first seen {date(f.firstDetectedAt)} &middot; last {date(f.lastDetectedAt)}
                      {f.reviewedBy && ` · reviewed by ${f.reviewedBy}`}
                    </span>
                    {f.status === 'OPEN' && <button className="btn ghost sm" onClick={() => setDismissing(f)}>Not a concern</button>}
                  </div>
                </div>
              ))}
            </div>
          </div>

          <div>
            <h3 style={{ marginBottom: 10 }}>Complaints against this student ({data.complaintsAgainst.length})</h3>
            {data.complaintsAgainst.length ? <CaseTable cases={data.complaintsAgainst} linkTo={(c) => `/admin/disputes/${c.id}`} showComplainant />
              : <p className="faint">None.</p>}
          </div>
          {data.complaintsFiled.length > 0 && (
            <div>
              <h3 style={{ marginBottom: 10 }}>Complaints filed by this student ({data.complaintsFiled.length})</h3>
              <CaseTable cases={data.complaintsFiled} linkTo={(c) => `/admin/disputes/${c.id}`} />
            </div>
          )}

          <div className="card">
            <div className="card-head"><h3>Deals</h3><span className="faint">{data.deals.length}</span></div>
            <div className="table-wrap">
              <table className="table">
                <thead><tr><th>Item</th><th>Role</th><th>Status</th><th className="right">Amount</th><th>Date</th></tr></thead>
                <tbody>
                  {data.deals.length === 0 && <tr><td colSpan={5} className="faint">No deals yet.</td></tr>}
                  {data.deals.map((d) => (
                    <tr key={d.kind + d.id}>
                      <td><Link to={`/deals/${d.kind.toLowerCase()}/${d.id}`}>{d.itemTitle}</Link></td>
                      <td className="small">{label(d.role)}</td>
                      <td><Status value={d.status} /></td>
                      <td className="right num">{d.amount === null ? '-' : inr(d.amount)}</td>
                      <td className="faint">{date(d.createdAt)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>

          <div className="card">
            <div className="card-head"><h3>Reviews received</h3></div>
            <div className="card-body stack">
              {data.reviews.length === 0 && <p className="faint">No reviews.</p>}
              {data.reviews.map((r) => (
                <div key={r.id}>
                  <div className="row"><Stars value={r.rating} size={13} /><span className="small strong">{r.reviewer.name}</span><span className="faint">{date(r.createdAt)} &middot; {r.itemTitle}</span></div>
                  {r.comment && <p className="small">{r.comment}</p>}
                </div>
              ))}
            </div>
          </div>
        </div>

        <div className="stack lg">
          <div className="card pad stack">
            <h3 className="row"><ShieldCheck size={17} /> Account</h3>
            <dl className="kv">
              <dt>E-mail</dt><dd>{p.email}</dd>
              <dt>Phone</dt><dd>{p.phone || '-'}</dd>
              <dt>Verification</dt><dd><Status value={p.verificationStatus} /></dd>
              <dt>Standing</dt><dd><Status value={p.trustCategory} /></dd>
              <dt>Status</dt><dd><Status value={p.status} /></dd>
              {p.listingRestrictedUntil && <><dt>No listings until</dt><dd>{dateTime(p.listingRestrictedUntil)}</dd></>}
              {p.tradingRestrictedUntil && <><dt>No trading until</dt><dd>{dateTime(p.tradingRestrictedUntil)}</dd></>}
              <dt>Joined</dt><dd>{date(p.joined)}</dd>
              <dt>Last sign-in</dt><dd>{p.lastLogin ? dateTime(p.lastLogin) : '-'}</dd>
              {p.demo && <><dt>Data</dt><dd>Synthetic demo account</dd></>}
            </dl>
          </div>
          <div className="card">
            <div className="card-head"><h3 className="row"><History size={16} /> Decision history</h3></div>
            <div className="card-body stack">
              {data.history.length === 0 && <p className="faint">No decisions yet.</p>}
              {data.history.map((h) => (
                <div key={h.id}>
                  <div className="strong small">{label(h.action)}</div>
                  <div className="faint">{h.admin?.name} &middot; {dateTime(h.createdAt)}</div>
                  {h.reason && <p className="small">{h.reason}</p>}
                  {h.details && <p className="faint">{h.details}</p>}
                </div>
              ))}
            </div>
          </div>
        </div>
      </div>

      {deciding && <ActionDialog userId={p.id} onClose={() => setDeciding(false)} onDone={reload} />}
      {dismissing && (
        <ReasonDialog title={`Dismiss "${dismissing.label}"`} confirm="Dismiss signal"
                      description="The signal stays in the history. It is raised again only if new evidence appears."
                      onSubmit={(reason) => post(`/api/admin/trust/flags/${dismissing.id}/dismiss`, { reason }).then(reload)}
                      onClose={() => setDismissing(null)} />
      )}
    </>
  );
}
